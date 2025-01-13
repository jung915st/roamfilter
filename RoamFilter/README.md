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

curl --location 'https://ncloud.tc.edu.tw/api/events/search' \
--header 'Content-Type: application/json' \
--data '{"stime":"2025-01-07 17:03:00", "etime":"2025-01-07 17:05:00","type":1, "srcip": "
120.109.250.123", "group_id":0}'

time,device,hit_count,event_type,event,severity,protocol,src_ip,src_loc,src_port,dst_ip,dst_loc,dst_port,action,session,packet,byte,src_nat_ip,dst_nat_ip,src_nat_port,dst_nat_port,src_intf,dst_intf,policy_id,session_id,auth_user,src_mac,dst_mac,status,src_host,dst_host,path,argument,src_user,dst_user,application,ap_ssid,ap_station,mail_from,mail_to,agent,category,vlan,response_time,src_as,dst_as,mpls_label,log_time,counter1,counter2,counter3,url,device_name,http_method,rule_id,src_zone,dst_zone,response_code,rssi,risk,ext1,ext2,ext3,ext4,ext5,ext6,ext7,ext8,ext9,ext10,ext11,ext12,ext13,ext14,ext15,ext16,ext17,ext18,ext19,ext20,src_segment_id,dst_segment_id,reputation_category,reputation_score
"2025-01-07 17:03:10","FortiGate3700D-VDOM","1","traffic","","Notice","TCP","10.255.145.230","  ","
47390","163.17.40.1","TW","53","1","1","6/5","367/1009","120.109.250.123","","47390","0","Eduroam","
WAN-WiFi","15","2919869832","","00:08:22:86:F6:FB","","close;snat","
android-fd5a646e86ef4964","","","","","","DNS:DNS","","","","","Android","forward ;
Network.Service","0","0","0","0","0","2025-01-07 17:03:10","2","0","0","","VDOM-FGT3700D","","","
lan","wan","","","elevated","vd=WiFi-VDOM","level=notice","","","applist=default","
eventtime=1736240589651456089","policyname=Eduroam-Private-NAT2","","","","","
policytype=policy","","","","","appid=16195","appact=detected","","srchwvendor=InPro Comm
srcswversion=7.0 ","2923","1","","0"

error msg:{
"ack": 0,
"msg": "Error. Please input valid parameters or check the format of parameters and qutation marks."
}