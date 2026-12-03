-- TEST-ONLY (Gate B Proof 1 (e), D4-37 AU-3). Step 1 of the 3-step migration chain used ONLY by Proof 1 (e) and (n)
-- scratch databases; this location is never configured for any other database and never on the production classpath.
CREATE TABLE gateb_p1e_step1 (id integer PRIMARY KEY);
INSERT INTO gateb_p1e_step1 (id) VALUES (1);
