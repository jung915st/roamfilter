SHOW COLUMNS FROM lk_ip4_in;
+-----------+---------------+------+-----+---------------------+----------------+
| Field | Type | Null | Key | Default | Extra |
+-----------+---------------+------+-----+---------------------+----------------+
| lk_p_id | int(11)       | NO | PRI | NULL | auto_increment |
| ip_addr | varchar(15)   | NO | | NULL | |
| u_id | int(11)       | YES | | NULL | |
| s_dt | timestamp | NO | | current_timestamp() | |
| e_dt | timestamp | NO | | 0000-00-00 00:00:00 | |
| lk_reason | varchar(250)  | YES | | NULL | |
| lk_state | int(11)       | YES | | 1 | |
| flow | int(11)       | YES | | NULL | |
| wlan_user | varchar(255)  | YES | | NULL | |
| l_dt | datetime | NO | | 0000-00-00 00:00:00 | |
| log | varchar(2048) | YES | | NULL | |
+-----------+---------------+------+-----+---------------------+----------------+
