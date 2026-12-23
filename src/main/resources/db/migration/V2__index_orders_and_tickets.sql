-- PostgreSQL does not index foreign keys by itself. These columns are used by order history, cancellation and reports.
CREATE INDEX idx_orders_user ON orders(user_id);
CREATE INDEX idx_orders_event ON orders(event_id);
CREATE INDEX idx_tickets_order ON tickets(order_id);
CREATE INDEX idx_tickets_ticket_type ON tickets(ticket_type_id);
