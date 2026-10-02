CREATE INDEX idx_vehicles_type_city_price ON vehicles (type, city, price_per_day);
CREATE INDEX idx_vehicles_city_price ON vehicles (city, price_per_day);
CREATE INDEX idx_vehicles_price ON vehicles (price_per_day);
CREATE INDEX idx_vehicles_created ON vehicles (created_at);
