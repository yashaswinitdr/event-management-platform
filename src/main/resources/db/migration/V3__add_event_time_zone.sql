-- start_date and end_date are local times at the venue. Without the zone nobody can tell when an event really starts.
-- UTC is what the server used for existing events so far.
ALTER TABLE events ADD COLUMN time_zone VARCHAR(50) NOT NULL DEFAULT 'UTC';
