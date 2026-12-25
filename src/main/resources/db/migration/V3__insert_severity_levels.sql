-- Official CVSS v3.1 severity ranges, with the number of days to fix a vulnerability of each level.

INSERT INTO severity_level (code, min_score, max_score, sla_days)
VALUES ('NONE',     0.0,  0.0, 365),
       ('LOW',      0.1,  3.9, 180),
       ('MEDIUM',   4.0,  6.9,  90),
       ('HIGH',     7.0,  8.9,  30),
       ('CRITICAL', 9.0, 10.0,   7);
