BEGIN;

LOCK TABLE vehicles IN SHARE ROW EXCLUSIVE MODE;

INSERT INTO vehicles (make, model, year, price, mileage, body_style, accident_status)
SELECT 'Nissan', 'Leaf', 2019, demo.price, demo.mileage, 'Hatchback', 'UNKNOWN'
FROM (
    VALUES (18000, 40000), (21000, 60000)
) AS demo(price, mileage)
WHERE NOT EXISTS (
    SELECT 1
    FROM vehicles v
    WHERE v.make = 'Nissan'
      AND v.model = 'Leaf'
      AND v.year = 2019
      AND v.mileage = demo.mileage
);

COMMIT;