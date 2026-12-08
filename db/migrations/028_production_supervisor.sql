SET search_path TO factory;

INSERT INTO role (code, name) VALUES ('PRODUCTION_SUPERVISOR', 'Production supervisor')
ON CONFLICT (code) DO NOTHING;

UPDATE role SET name = 'Production supervisor' WHERE code = 'PRODUCTION_SUPERVISOR';

UPDATE user_factory_access SET role_code = 'PRODUCTION_SUPERVISOR' WHERE role_code = 'PREPARATION_SUPERVISOR';

UPDATE app_user SET display_name = 'Production Supervisor' WHERE login_name = 'preparation';

DELETE FROM role WHERE code = 'PREPARATION_SUPERVISOR';
