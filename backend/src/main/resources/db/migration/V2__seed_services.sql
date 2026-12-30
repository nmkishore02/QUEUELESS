-- Reference data: the services customers can queue for.
INSERT INTO services (name, code, description, avg_service_minutes, active, created_at) VALUES
    ('Account Opening',   'A', 'Open a new savings or current account',     15, b'1', UTC_TIMESTAMP(6)),
    ('Cash Deposit',      'B', 'Deposit cash or cheques at the counter',     5, b'1', UTC_TIMESTAMP(6)),
    ('Loan Enquiry',      'C', 'Discuss loan options with an officer',      20, b'1', UTC_TIMESTAMP(6)),
    ('Customer Support',  'D', 'General questions and complaint handling',  10, b'1', UTC_TIMESTAMP(6));
