INSERT INTO clients (name, phone, email, city) VALUES
('Ananya Rao', '9876543210', 'ananya@example.com', 'Chennai'),
('Rahul Mehta', '9123456780', 'rahul@example.com', 'Bengaluru'),
('Priya Nair', '9988776655', 'priya@example.com', 'Kochi'),
('Vikram Singh', '9001122334', 'vikram@example.com', 'Hyderabad');

INSERT INTO projects (client_id, title, room_type, style, budget, status, start_date, due_date, notes) VALUES
(1, '2BHK Living Room Makeover', 'Living Room', 'Modern',      350000.00, 'IN_PROGRESS', '2026-04-01', '2026-05-15', 'Warm neutral palette, wall-mounted TV unit'),
(1, 'Modular Kitchen Refresh',     'Kitchen',     'Contemporary',220000.00, 'PLANNED',     '2026-05-20', '2026-06-30', 'Soft-close cabinets, quartz countertop'),
(2, 'Master Bedroom Suite',        'Bedroom',     'Minimal',     280000.00, 'IN_PROGRESS', '2026-03-20', '2026-04-25', 'Wardrobe + false ceiling with cove lights'),
(3, 'Cafe-style Balcony',          'Balcony',     'Bohemian',     60000.00, 'COMPLETED',   '2026-02-01', '2026-02-20', 'Deck tiles, planters, hanging lights'),
(4, 'Home Office Setup',           'Office',      'Industrial',  150000.00, 'PLANNED',     '2026-06-01', '2026-06-20', 'Desk wall, acoustic panels, storage');

INSERT INTO materials (project_id, name, quantity, unit_cost) VALUES
(1, 'Italian laminate panels', 12, 3200.00),
(1, 'Warm LED strip (5m)',      4,  850.00),
(1, 'Fabric sofa (3-seater)',   1, 65000.00),
(2, 'Quartz slab',              2, 28000.00),
(2, 'Soft-close hinges',       24,   450.00),
(3, 'Wardrobe plywood (8x4)',  10,  4200.00),
(3, 'Cove light profile',       6,  1200.00),
(4, 'Outdoor deck tiles',      30,   350.00),
(4, 'Hanging planters',         6,   900.00),
(5, 'Acoustic panel set',       4,  5500.00);
