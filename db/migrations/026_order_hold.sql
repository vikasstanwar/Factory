SET search_path TO factory;

CREATE TABLE IF NOT EXISTS order_hold (
    id TEXT NOT NULL PRIMARY KEY,
    order_id TEXT NOT NULL REFERENCES customer_order(id),
    reason TEXT NOT NULL,
    comment TEXT NOT NULL,
    previous_status TEXT NOT NULL,
    held_by TEXT NOT NULL,
    held_on TEXT NOT NULL
);
