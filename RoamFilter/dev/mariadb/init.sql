CREATE TABLE IF NOT EXISTS roam_data (
    lk_pid_id VARCHAR(255) PRIMARY KEY,
    ip_addr VARCHAR(255) NOT NULL,
    u_id VARCHAR(255) NOT NULL,
    s_dt DATETIME NOT NULL,
    e_dt DATETIME NOT NULL,
    lk_reason VARCHAR(255) NOT NULL,
    lk_state VARCHAR(255) NOT NULL,
    flow VARCHAR(255) NOT NULL,
    log TEXT NOT NULL
);

INSERT INTO roam_data (lk_pid_id, ip_addr, u_id, s_dt, e_dt, lk_reason, lk_state, flow, log) VALUES
('1', '192.168.1.1', '895', '2023-01-01 10:00:00', '2023-01-01 12:00:00', 'IPS', '1', '5', 'log1,log2,log3'),
('2', '192.168.1.2', '896', '2023-01-02 11:00:00', '2023-01-02 13:00:00', 'netflow', '0', '3', 'log4,log5'),
('3', '192.168.1.3', '897', '2023-01-03 12:00:00', '2023-01-03 14:00:00', 'IPS', '1', '7', 'log6,log7,log8,log9'),
('4', '192.168.1.4', '898', '2023-01-04 13:00:00', '2023-01-04 15:00:00', 'netflow', '0', '2', 'log10,log11'),
('5', '192.168.1.5', '899', '2023-01-05 14:00:00', '2023-01-05 16:00:00', 'IPS', '1', '4', 'log12,log13,log14');
