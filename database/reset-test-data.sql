-- QUEUELESS - return the database to a clean test baseline.
-- Removes every token and every user except administrators, and any service
-- beyond the four seeded ones. Run before a manual test cycle, a Postman run
-- or a Selenium run so results do not depend on leftovers.
-- NEVER run this against data you want to keep.

DELETE FROM token_status_history;
DELETE FROM tokens;
DELETE FROM token_sequences;
DELETE FROM users WHERE role <> 'ADMIN';
DELETE FROM services WHERE code NOT IN ('A', 'B', 'C', 'D');
UPDATE services SET active = b'1' WHERE code IN ('A', 'B', 'C', 'D');
UPDATE services SET name = 'Account Opening',  avg_service_minutes = 15 WHERE code = 'A';
UPDATE services SET name = 'Cash Deposit',     avg_service_minutes = 5  WHERE code = 'B';
UPDATE services SET name = 'Loan Enquiry',     avg_service_minutes = 20 WHERE code = 'C';
UPDATE services SET name = 'Customer Support', avg_service_minutes = 10 WHERE code = 'D';
