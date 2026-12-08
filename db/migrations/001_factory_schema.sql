-- Factory shared store, version 001.
-- Mirrors the on-device SQLDelight model, then adds the workflow tables named in docs/fsd.md.
-- Quantities and amounts stay text. This migration does not invent a currency, a wastage rate, a conversion, or a rounding rule.
-- The phone app still writes to SQLDelight. These tables are the shared store.

CREATE SCHEMA IF NOT EXISTS factory;

CREATE TABLE IF NOT EXISTS factory.schema_migration (
    version TEXT PRIMARY KEY,
    applied_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE OR REPLACE FUNCTION factory.reject_change()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    RAISE EXCEPTION '% is append-only', TG_TABLE_NAME;
END;
$$;

-- Identity and access -------------------------------------------------------

CREATE TABLE IF NOT EXISTS factory.factory (
    id TEXT PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    name TEXT NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS factory.role (
    code TEXT PRIMARY KEY,
    name TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS factory.app_user (
    id TEXT PRIMARY KEY,
    login_name TEXT NOT NULL UNIQUE,
    display_name TEXT NOT NULL,
    password_hash TEXT NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS factory.user_factory_access (
    user_id TEXT NOT NULL REFERENCES factory.app_user(id),
    factory_id TEXT NOT NULL REFERENCES factory.factory(id),
    role_code TEXT NOT NULL REFERENCES factory.role(code),
    created_at TEXT NOT NULL,
    PRIMARY KEY (user_id, factory_id, role_code)
);

INSERT INTO factory.role (code, name) VALUES
    ('OWNER', 'Owner / management'),
    ('ORDER_COORDINATOR', 'Customer/order coordinator'),
    ('SAMPLE_COORDINATOR', 'Sample/design coordinator'),
    ('PROCUREMENT', 'Procurement'),
    ('STOREKEEPER', 'Storekeeper'),
    ('PROCESSING_COORDINATOR', 'External processing coordinator'),
    ('PREPARATION_SUPERVISOR', 'Warping/preparation supervisor'),
    ('WEAVING_MASTER', 'Weaving master/supervisor'),
    ('WORKER', 'Artisan/worker'),
    ('QUALITY_INSPECTOR', 'Quality inspector'),
    ('FINISHING_OPERATOR', 'Finishing/packing operator'),
    ('DISPATCH_CLERK', 'Dispatch clerk'),
    ('ACCOUNTS_PAYROLL', 'Accounts/payroll'),
    ('FACTORY_ADMIN', 'Factory admin'),
    ('SYSTEM_ADMIN', 'System admin')
ON CONFLICT (code) DO NOTHING;

-- WF-00 master data ---------------------------------------------------------

CREATE TABLE IF NOT EXISTS factory.party (
    id TEXT PRIMARY KEY,
    factory_id TEXT NOT NULL REFERENCES factory.factory(id),
    kind TEXT NOT NULL CHECK (kind IN ('CUSTOMER', 'SUPPLIER', 'WORKER')),
    name TEXT NOT NULL,
    phone TEXT,
    address TEXT,
    city TEXT,
    region TEXT,
    postal_code TEXT,
    gstin TEXT,
    contact_name TEXT,
    email TEXT,
    status TEXT NOT NULL CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_at TEXT NOT NULL,
    created_by TEXT NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS party_name ON factory.party (factory_id, kind, name);

CREATE TABLE IF NOT EXISTS factory.party_contact (
    id TEXT PRIMARY KEY,
    party_id TEXT NOT NULL REFERENCES factory.party(id),
    name TEXT NOT NULL,
    phone TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS factory.loom (
    id TEXT PRIMARY KEY,
    factory_id TEXT NOT NULL REFERENCES factory.factory(id),
    code TEXT NOT NULL,
    loom_type TEXT NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('AVAILABLE', 'DOWN', 'RETIRED')),
    created_at TEXT NOT NULL,
    created_by TEXT NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS loom_code ON factory.loom (factory_id, code);

CREATE TABLE IF NOT EXISTS factory.loom_allocation (
    id TEXT PRIMARY KEY,
    loom_id TEXT NOT NULL REFERENCES factory.loom(id),
    ends_at TEXT
);

CREATE TABLE IF NOT EXISTS factory.worker_loom_assignment (
    id TEXT PRIMARY KEY,
    factory_id TEXT NOT NULL REFERENCES factory.factory(id),
    worker_id TEXT NOT NULL REFERENCES factory.party(id),
    loom_id TEXT NOT NULL REFERENCES factory.loom(id),
    starts_on TEXT NOT NULL,
    ends_on TEXT NOT NULL,
    end_reason TEXT
);

-- Specification catalog. An approved row is not edited. A new approval supersedes it.

CREATE TABLE IF NOT EXISTS factory.spec_version (
    id TEXT PRIMARY KEY,
    factory_id TEXT NOT NULL REFERENCES factory.factory(id),
    product TEXT NOT NULL,
    version_label TEXT NOT NULL,
    construction TEXT NOT NULL,
    colour TEXT NOT NULL,
    unit TEXT NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('DRAFT', 'APPROVED', 'SUPERSEDED')),
    created_at TEXT NOT NULL,
    created_by TEXT NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS spec_version_label ON factory.spec_version (factory_id, product, version_label);

CREATE TABLE IF NOT EXISTS factory.spec_step (
    id TEXT PRIMARY KEY,
    spec_id TEXT NOT NULL REFERENCES factory.spec_version(id),
    step_order INTEGER NOT NULL,
    name TEXT NOT NULL,
    place TEXT NOT NULL CHECK (place IN ('INTERNAL', 'EXTERNAL')),
    required BOOLEAN NOT NULL
);

-- WF-01 orders and samples --------------------------------------------------

CREATE TABLE IF NOT EXISTS factory.customer_order (
    id TEXT PRIMARY KEY,
    factory_id TEXT NOT NULL REFERENCES factory.factory(id),
    party_id TEXT NOT NULL REFERENCES factory.party(id),
    reference TEXT NOT NULL,
    ordered_on TEXT NOT NULL,
    due_on TEXT NOT NULL,
    status TEXT NOT NULL,
    kind TEXT NOT NULL DEFAULT 'JOB_WORK' CHECK (kind IN ('PURCHASE', 'JOB_WORK')),
    allowed_variance TEXT NOT NULL DEFAULT ''
);

CREATE UNIQUE INDEX IF NOT EXISTS customer_order_reference ON factory.customer_order (factory_id, reference);

CREATE TABLE IF NOT EXISTS factory.order_line (
    id TEXT PRIMARY KEY,
    order_id TEXT NOT NULL REFERENCES factory.customer_order(id),
    product TEXT NOT NULL,
    quantity TEXT NOT NULL,
    unit TEXT NOT NULL,
    rate_basis TEXT NOT NULL,
    sample_required INTEGER NOT NULL,
    spec_version TEXT NOT NULL,
    image BYTEA,
    rate_amount TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS factory.sample_revision (
    id TEXT PRIMARY KEY,
    order_id TEXT NOT NULL REFERENCES factory.customer_order(id),
    revision INTEGER NOT NULL,
    status TEXT NOT NULL,
    feedback TEXT,
    evidence TEXT
);

-- WF-02 yarn, purchases, and the stock ledger -------------------------------

CREATE TABLE IF NOT EXISTS factory.purchase_order (
    id TEXT PRIMARY KEY,
    factory_id TEXT NOT NULL REFERENCES factory.factory(id),
    supplier_id TEXT NOT NULL REFERENCES factory.party(id),
    customer_id TEXT REFERENCES factory.party(id),
    yarn_count TEXT NOT NULL,
    colour TEXT NOT NULL,
    form TEXT NOT NULL,
    quantity TEXT NOT NULL,
    unit TEXT NOT NULL,
    price_amount TEXT NOT NULL,
    expected_on TEXT NOT NULL,
    ownership TEXT NOT NULL CHECK (ownership IN ('FACTORY', 'CUSTOMER')),
    created_at TEXT NOT NULL,
    created_by TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS factory.yarn_receipt (
    id TEXT PRIMARY KEY,
    factory_id TEXT NOT NULL REFERENCES factory.factory(id),
    party_id TEXT NOT NULL REFERENCES factory.party(id),
    lot TEXT NOT NULL,
    quantity TEXT NOT NULL,
    unit TEXT NOT NULL,
    ownership TEXT NOT NULL CHECK (ownership IN ('FACTORY', 'CUSTOMER')),
    received_on TEXT NOT NULL,
    received_by TEXT NOT NULL,
    idempotency_key TEXT NOT NULL,
    yarn_type TEXT,
    quality TEXT,
    color TEXT,
    yarn_count TEXT,
    form TEXT,
    image BYTEA,
    vehicle_number TEXT,
    driver_name TEXT,
    driver_phone TEXT,
    order_id TEXT REFERENCES factory.customer_order(id),
    price_amount TEXT NOT NULL DEFAULT ''
);

CREATE UNIQUE INDEX IF NOT EXISTS yarn_receipt_idempotency ON factory.yarn_receipt (factory_id, idempotency_key);

CREATE TABLE IF NOT EXISTS factory.supplier_bill (
    id TEXT PRIMARY KEY,
    factory_id TEXT NOT NULL REFERENCES factory.factory(id),
    purchase_id TEXT REFERENCES factory.purchase_order(id),
    receipt_id TEXT REFERENCES factory.yarn_receipt(id),
    party_id TEXT NOT NULL REFERENCES factory.party(id),
    reference TEXT NOT NULL,
    billed_on TEXT NOT NULL,
    quantity TEXT NOT NULL,
    unit TEXT NOT NULL,
    rate_amount TEXT NOT NULL,
    amount TEXT NOT NULL,
    issued_by TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS factory.supplier_bill_void (
    bill_id TEXT PRIMARY KEY REFERENCES factory.supplier_bill(id),
    reason TEXT NOT NULL,
    voided_on TEXT NOT NULL,
    voided_by TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS factory.processing_job (
    id TEXT PRIMARY KEY,
    factory_id TEXT NOT NULL REFERENCES factory.factory(id),
    vendor_id TEXT NOT NULL REFERENCES factory.party(id),
    expected_return_qty TEXT NOT NULL,
    actual_return_qty TEXT,
    loss_qty TEXT,
    loss_disposition TEXT,
    charge_amount TEXT,
    created_at TEXT NOT NULL,
    created_by TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS factory.preparation_job (
    id TEXT PRIMARY KEY,
    factory_id TEXT NOT NULL REFERENCES factory.factory(id),
    order_line_id TEXT REFERENCES factory.order_line(id),
    loss_qty TEXT,
    loss_disposition TEXT,
    created_at TEXT NOT NULL,
    created_by TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS factory.preparation_output (
    id TEXT PRIMARY KEY,
    job_id TEXT NOT NULL REFERENCES factory.preparation_job(id),
    lot TEXT NOT NULL,
    quantity TEXT NOT NULL,
    unit TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS factory.stock_movement (
    id TEXT PRIMARY KEY,
    factory_id TEXT NOT NULL REFERENCES factory.factory(id),
    receipt_id TEXT NOT NULL REFERENCES factory.yarn_receipt(id),
    lot TEXT NOT NULL,
    party_id TEXT NOT NULL REFERENCES factory.party(id),
    kind TEXT NOT NULL CHECK (kind IN (
        'RECEIPT', 'ISSUE', 'TRANSFER', 'PROCESSING_SEND', 'PROCESSING_RETURN',
        'CONSUMPTION', 'WASTE', 'RETURN', 'ADJUSTMENT'
    )),
    quantity TEXT NOT NULL,
    unit TEXT NOT NULL,
    ownership TEXT NOT NULL CHECK (ownership IN ('FACTORY', 'CUSTOMER')),
    occurred_on TEXT NOT NULL,
    actor_id TEXT NOT NULL,
    processing_job_id TEXT REFERENCES factory.processing_job(id),
    preparation_job_id TEXT REFERENCES factory.preparation_job(id)
);

CREATE TABLE IF NOT EXISTS factory.stock_adjustment_approval (
    movement_id TEXT PRIMARY KEY REFERENCES factory.stock_movement(id),
    approved_by TEXT NOT NULL,
    approved_at TEXT NOT NULL,
    reason TEXT NOT NULL
);

CREATE OR REPLACE FUNCTION factory.reject_self_approval()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    creator TEXT;
BEGIN
    SELECT actor_id INTO creator FROM factory.stock_movement WHERE id = NEW.movement_id;
    IF creator IS NOT DISTINCT FROM NEW.approved_by THEN
        RAISE EXCEPTION 'the creator of a stock adjustment cannot approve it';
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS stock_adjustment_no_self_approval ON factory.stock_adjustment_approval;
CREATE TRIGGER stock_adjustment_no_self_approval
    BEFORE INSERT OR UPDATE ON factory.stock_adjustment_approval
    FOR EACH ROW EXECUTE FUNCTION factory.reject_self_approval();

-- WF-04 production ----------------------------------------------------------

CREATE TABLE IF NOT EXISTS factory.weaving_job (
    id TEXT PRIMARY KEY,
    factory_id TEXT NOT NULL REFERENCES factory.factory(id),
    order_id TEXT NOT NULL REFERENCES factory.customer_order(id),
    loom_id TEXT NOT NULL REFERENCES factory.loom(id),
    worker_id TEXT NOT NULL REFERENCES factory.party(id),
    master_user_id TEXT,
    inspector_user_id TEXT,
    starts_on TEXT NOT NULL,
    ends_on TEXT NOT NULL,
    rate_amount TEXT NOT NULL,
    rate_basis TEXT NOT NULL,
    end_reason TEXT
);

CREATE TABLE IF NOT EXISTS factory.worker_rate (
    id TEXT PRIMARY KEY,
    factory_id TEXT NOT NULL REFERENCES factory.factory(id),
    worker_id TEXT NOT NULL REFERENCES factory.party(id),
    effective_on TEXT NOT NULL,
    amount TEXT NOT NULL,
    currency TEXT NOT NULL,
    rate_basis TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS factory.output_entry (
    id TEXT PRIMARY KEY,
    order_id TEXT NOT NULL UNIQUE REFERENCES factory.customer_order(id),
    good_qty TEXT NOT NULL,
    rejected_qty TEXT NOT NULL,
    rework_qty TEXT NOT NULL,
    unit TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS factory.inspection_entry (
    id TEXT PRIMARY KEY,
    order_id TEXT NOT NULL UNIQUE REFERENCES factory.customer_order(id),
    inspected_qty TEXT NOT NULL,
    accepted_qty TEXT NOT NULL,
    held_qty TEXT NOT NULL,
    rejected_qty TEXT NOT NULL,
    rework_qty TEXT NOT NULL,
    released_qty TEXT NOT NULL,
    unit TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS factory.daily_production (
    id TEXT PRIMARY KEY,
    factory_id TEXT NOT NULL REFERENCES factory.factory(id),
    order_id TEXT NOT NULL REFERENCES factory.customer_order(id),
    job_id TEXT NOT NULL REFERENCES factory.weaving_job(id),
    worker_id TEXT NOT NULL REFERENCES factory.party(id),
    loom_id TEXT NOT NULL REFERENCES factory.loom(id),
    worked_on TEXT NOT NULL,
    quantity TEXT NOT NULL,
    unit TEXT NOT NULL,
    disposition TEXT NOT NULL CHECK (disposition IN ('good', 'rejected', 'rework')),
    rate_amount TEXT NOT NULL,
    rate_basis TEXT NOT NULL,
    recorded_by TEXT NOT NULL,
    image BYTEA,
    weight TEXT,
    grams_per_unit TEXT,
    comment TEXT
);

-- WF-06 dispatch and the customer bill --------------------------------------

CREATE TABLE IF NOT EXISTS factory.dispatch_order (
    id TEXT PRIMARY KEY,
    factory_id TEXT NOT NULL REFERENCES factory.factory(id),
    party_id TEXT NOT NULL REFERENCES factory.party(id),
    reference TEXT NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('IN_PROCESS', 'DONE', 'PARTIAL', 'RETURNED')),
    receiver_name TEXT NOT NULL DEFAULT '',
    comment TEXT NOT NULL DEFAULT '',
    evidence BYTEA
);

CREATE UNIQUE INDEX IF NOT EXISTS dispatch_order_reference ON factory.dispatch_order (factory_id, reference);

CREATE TABLE IF NOT EXISTS factory.order_shipment (
    id TEXT PRIMARY KEY,
    order_id TEXT NOT NULL REFERENCES factory.customer_order(id),
    quantity TEXT NOT NULL,
    weight TEXT NOT NULL DEFAULT '',
    dispatch_id TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS factory.yarn_return (
    id TEXT PRIMARY KEY,
    order_id TEXT NOT NULL REFERENCES factory.customer_order(id),
    returned_on TEXT NOT NULL,
    quantity TEXT NOT NULL,
    lot TEXT NOT NULL DEFAULT '',
    dispatch_id TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS factory.delivery_mark (
    line_id TEXT PRIMARY KEY,
    status TEXT NOT NULL,
    comment TEXT NOT NULL DEFAULT '',
    evidence BYTEA
);

CREATE TABLE IF NOT EXISTS factory.order_invoice (
    id TEXT PRIMARY KEY,
    factory_id TEXT NOT NULL REFERENCES factory.factory(id),
    order_id TEXT NOT NULL REFERENCES factory.customer_order(id),
    yarn_total TEXT NOT NULL,
    yarn_unit TEXT NOT NULL,
    delivered_total TEXT NOT NULL,
    delivered_unit TEXT NOT NULL,
    allowance_percent TEXT NOT NULL,
    variance TEXT NOT NULL,
    issued_on TEXT NOT NULL,
    issued_by TEXT NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS order_invoice_order ON factory.order_invoice (order_id);

-- WF-07 payments recorded so far. Advances, deductions, and rounding stay out until those rules exist.

CREATE TABLE IF NOT EXISTS factory.worker_payment (
    id TEXT PRIMARY KEY,
    factory_id TEXT NOT NULL REFERENCES factory.factory(id),
    worker_id TEXT NOT NULL REFERENCES factory.party(id),
    paid_on TEXT NOT NULL,
    reference TEXT NOT NULL,
    amount TEXT NOT NULL,
    currency TEXT NOT NULL,
    idempotency_key TEXT
);

CREATE UNIQUE INDEX IF NOT EXISTS worker_payment_idempotency ON factory.worker_payment (factory_id, idempotency_key);

-- Audit is insert-only.

CREATE TABLE IF NOT EXISTS factory.audit_event (
    id TEXT PRIMARY KEY,
    entity TEXT NOT NULL,
    action TEXT NOT NULL,
    before_text TEXT,
    after_text TEXT,
    reason TEXT,
    actor_id TEXT NOT NULL,
    at TEXT NOT NULL
);

-- Posted stock, approved output, issued bills, and paid amounts are not rewritten.

DO $$
DECLARE
    locked TEXT;
BEGIN
    FOREACH locked IN ARRAY ARRAY[
        'audit_event', 'yarn_receipt', 'stock_movement', 'supplier_bill', 'supplier_bill_void',
        'daily_production', 'order_shipment', 'yarn_return', 'order_invoice', 'worker_payment'
    ]
    LOOP
        EXECUTE format('DROP TRIGGER IF EXISTS %I_append_only ON factory.%I', locked, locked);
        EXECUTE format(
            'CREATE TRIGGER %I_append_only BEFORE UPDATE OR DELETE ON factory.%I FOR EACH ROW EXECUTE FUNCTION factory.reject_change()',
            locked, locked
        );
    END LOOP;
END $$;

INSERT INTO factory.schema_migration (version) VALUES ('001')
ON CONFLICT (version) DO NOTHING;
