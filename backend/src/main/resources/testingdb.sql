BEGIN;

LOCK TABLE vehicles IN SHARE ROW EXCLUSIVE MODE;
INSERT INTO vehicles (make, model, year, price, mileage, body_style, accident_status)
SELECT demo.make, demo.model, demo.year, demo.price, demo.mileage,
       demo.body_style, demo.accident_status
FROM (
    VALUES
        ('Nissan',     'Leaf',           2019, 18000, 40000, 'Hatchback', 'UNKNOWN'),
        ('Nissan',     'Leaf',           2019, 21000, 60000, 'Hatchback', 'UNKNOWN'),

        ('Tesla',      'Model 3',        2021, 37000, 40000, 'Sedan',     'NO_REPORTED_ACCIDENTS'),
        ('Tesla',      'Model 3',        2021, 33000, 60000, 'Sedan',     'ACCIDENT_REPORTED'),

        ('Hyundai',    'Kona Electric',  2022, 30000, 35000, 'SUV',       'NO_REPORTED_ACCIDENTS'),
        ('Hyundai',    'Kona Electric',  2022, 26000, 55000, 'SUV',       'UNKNOWN'),

        ('Chevrolet',  'Bolt EV',        2020, 22000, 45000, 'Hatchback', 'NO_REPORTED_ACCIDENTS'),
        ('Chevrolet',  'Bolt EV',        2020, 18000, 75000, 'Hatchback', 'ACCIDENT_REPORTED'),

        ('Ford',       'Mustang Mach-E', 2022, 42000, 30000, 'SUV',       'NO_REPORTED_ACCIDENTS'),
        ('Ford',       'Mustang Mach-E', 2022, 36000, 60000, 'SUV',       'UNKNOWN'),

        ('Volkswagen', 'ID.4',           2021, 31000, 40000, 'SUV',       'NO_REPORTED_ACCIDENTS'),
        ('Volkswagen', 'ID.4',           2021, 27000, 70000, 'SUV',       'ACCIDENT_REPORTED')
) AS demo(make, model, year, price, mileage, body_style, accident_status)
WHERE NOT EXISTS (
    SELECT 1
    FROM vehicles v
    WHERE v.make = demo.make
      AND v.model = demo.model
      AND v.year = demo.year
      AND v.mileage = demo.mileage
);

COMMIT;