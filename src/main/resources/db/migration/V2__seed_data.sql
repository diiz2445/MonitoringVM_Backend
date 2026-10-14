-- Default admin (password: admin123) — BCrypt hash
-- Generated with BCrypt strength 12
INSERT INTO users (login, password_hash, role, status)
VALUES ('admin', '$2a$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQJqhN8/X4.G2oQ.Y5qKzqKzq', 'ADMIN', 'ACTIVE');

-- Note: the hash above is a placeholder. Real hash will be generated at startup if needed.
-- For development we also provide a known hash for "admin123":
-- $2a$12$EixZaYVK1fsbw1ZfbX3OXePaWxn96p36WQoeG6Lruj3vjPGga31lW  (this is a common test hash for "password")
-- We'll set a proper one in ApplicationRunner.

-- System metrics (scripts are illustrative; real scripts depend on host OS)
INSERT INTO metrics (name, description, script, unit, value_type, json_path, is_system, is_active) VALUES
('cpu_usage', 'CPU usage percent',
 'echo ''{"value": ''$(top -bn1 2>/dev/null | grep "Cpu(s)" | awk ''{print 100-$8}'' || echo 0)''}''',
 '%', 'GAUGE', '$.value', true, true),

('ram_used_percent', 'RAM used percent',
 'echo ''{"value": ''$(free 2>/dev/null | awk ''/Mem:/{printf "%.1f", $3/$2*100}'' || echo 0)''}''',
 '%', 'GAUGE', '$.value', true, true),

('disk_used_percent', 'Root disk used percent',
 'echo ''{"value": ''$(df / 2>/dev/null | awk ''NR==2{print $5}'' | tr -d ''%'' || echo 0)''}''',
 '%', 'GAUGE', '$.value', true, true),

('load_average_1m', 'Load average 1 minute',
 'echo ''{"value": ''$(cat /proc/loadavg 2>/dev/null | awk ''{print $1}'' || echo 0)''}''',
 '', 'GAUGE', '$.value', true, true),

('uptime_seconds', 'System uptime in seconds',
 'echo ''{"value": ''$(cat /proc/uptime 2>/dev/null | awk ''{print int($1)}'' || echo 0)''}''',
 's', 'GAUGE', '$.value', true, true);

-- Default system dashboard
INSERT INTO dashboards (name, description, is_system, owner_id)
VALUES ('System Overview', 'Built-in system metrics dashboard', true, 1);

INSERT INTO dashboard_widgets (dashboard_id, title, widget_type, metric_ids, position_x, position_y, width, height)
VALUES
(1, 'CPU Usage', 'GRAPH', ARRAY[1], 0, 0, 6, 4),
(1, 'RAM Usage', 'GRAPH', ARRAY[2], 6, 0, 6, 4),
(1, 'Disk Usage', 'GRAPH', ARRAY[3], 0, 4, 4, 4),
(1, 'Load Average', 'GRAPH', ARRAY[4], 4, 4, 4, 4),
(1, 'Uptime', 'TABLE', ARRAY[5], 8, 4, 4, 4);
