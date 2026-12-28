ALTER TABLE vehicles
    ADD COLUMN renter_id bigint REFERENCES customers(id) ON DELETE RESTRICT,
    ADD COLUMN rented_at timestamptz,
    ADD CONSTRAINT rental_complete CHECK ((renter_id IS NULL) = (rented_at IS NULL));

CREATE INDEX vehicles_renter_idx ON vehicles(renter_id);
CREATE UNIQUE INDEX one_car_per_customer ON vehicles(renter_id)
    WHERE type = 'CAR' AND renter_id IS NOT NULL;
