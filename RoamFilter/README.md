#step 1: get ip_addr from lk_ip4_in table at remote db.
#table: lk_ip4_in store IPS detection results.
#mysql:SHOW COLUMNS FROM lk_ip4_in;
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

#step 2: use ip_addr to get event data from ncloud api
#step 2.1: call ncloud api 1st time, using dst_ip, event as keyword and devip=163.17.40.32(IPS)
curl --insecure --location 'https://ncloud.tc.edu.tw/api/events/search' \
--header 'Content-Type: application/json' \
--data '{"stime":"2025-06-17 16:03:30", "etime":"2025-06-17 16:04:00","type":"1", "srcip": "120.109.251.96", "group_id":0}'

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

curl --location 'https://ncloud.tc.edu.tw/api/events/search' --header 'Content-Type:
application/json'
--data '{"stime":"2025-01-14 10:01:00", "etime":"2025-01-14 10:02:00","type":1, "devip":"
163.17.40.32","srcip":"120.109.249.102","group_id":"0"}'

time,device,hit_count,event_type,event,severity,protocol,src_ip,src_loc,src_port,dst_ip,dst_loc,dst_port,action,session,packet,byte,src_nat_ip,dst_nat_ip,src_nat_port,dst_nat_port,src_intf,dst_intf,policy_id,session_id,auth_user,src_mac,dst_mac,status,src_host,dst_host,path,argument,src_user,dst_user,application,ap_ssid,ap_station,mail_from,mail_to,agent,category,vlan,response_time,src_as,dst_as,mpls_label,log_time,counter1,counter2,counter3,url,device_name,http_method,rule_id,src_zone,dst_zone,response_code,rssi,risk,ext1,ext2,ext3,ext4,ext5,ext6,ext7,ext8,ext9,ext10,ext11,ext12,ext13,ext14,ext15,ext16,ext17,ext18,ext19,ext20,src_segment_id,dst_segment_id,reputation_category,reputation_score
"2025-01-14 10:01:58","FortiGate-3401E-IPS","1","ips","attack=Malware.Sinkhole,
hostname=mo.freeindoapp.com attackid=46581. backdoor: Malware.Sinkhole","High","TCP","
120.109.249.102","TW","48060","34.227.7.138","US","80","2","1","0","0","","","0","0","port8","
port7","336","4146423236","","","","dropped;high","","mo.freeindoapp.com","
/detail/getOfferListNew","enc=1","","","HTTP","","","","","","ips ; signature","0","0","0","0","0","
2025-01-14 10:01:59","0","0","0","mo.freeindoapp.com/detail/getOfferListNew?enc=1","
FortiGate-3401E-IPS","","","undefined","undefined","","","30","vd=IPS-VDOM","level=alert","
direction=outgoing","","attack=Malware.Sinkhole","eventtime=1736820119752730252","","
attackid=46581","craction=8192","","","policytype=policy","","","","
ref=http://www.fortinet.com/ids/VID46581","crscore=30","","","","1","3000016","","0"

#step2.2 : call ncloud api 2nd time, parse dst_ip as dstip value and remove event keyword, change devip=163.17.38.95(vdom) to find src_user and src_ip
curl --location 'https://ncloud.tc.edu.tw/api/events/search' --header 'Content-Type:
application/json'
--data '{"stime":"2025-01-14 10:01:00", "etime":"2025-01-14 10:02:00","type":1, "devip":"
163.17.38.95","dstip":"34.227.7.138","group_id":"0"}'

time,device,hit_count,event_type,event,severity,protocol,src_ip,src_loc,src_port,dst_ip,dst_loc,dst_port,action,session,packet,byte,src_nat_ip,dst_nat_ip,src_nat_port,dst_nat_port,src_intf,dst_intf,policy_id,session_id,auth_user,src_mac,dst_mac,status,src_host,dst_host,path,argument,src_user,dst_user,application,ap_ssid,ap_station,mail_from,mail_to,agent,category,vlan,response_time,src_as,dst_as,mpls_label,log_time,counter1,counter2,counter3,url,device_name,http_method,rule_id,src_zone,dst_zone,response_code,rssi,risk,ext1,ext2,ext3,ext4,ext5,ext6,ext7,ext8,ext9,ext10,ext11,ext12,ext13,ext14,ext15,ext16,ext17,ext18,ext19,ext20,src_segment_id,dst_segment_id,reputation_category,reputation_score
"2025-01-14 10:01:45","FortiGate3700D-VDOM","1","app-ctrl","hostname=mo.freeindoapp.com. Web.Client:
HTTP.BROWSER","Information","TCP","10.255.152.207","  ","48042","34.227.7.138","US","80","1","1","
0","0","","","0","0","Eduroam","WAN-WiFi","15","3514537414","","3A:CE:5A:8A:67:82","","pass","
RadiusServer","mo.freeindoapp.com","/detail/getOfferListNew","enc=1","king","","HTTP.BROWSER:
HTTP","","","","","","app-ctrl ; signature ; Web.Client","0","0","0","0","0","2025-01-14 10:01:45","
0","0","0","mo.freeindoapp.com/detail/getOfferListNew?enc=1","VDOM-FGT3700D","","","lan","
wan","","","medium","vd=WiFi-VDOM","level=information","direction=outgoing","","applist=default","
eventtime=1736820105748331328","","","","","","policytype=policy","","","","","
appid=15893","","","","2923","3000016","","0"

#step 3: write or remove ip_addr into HP Aruba APIs
#HP Aruba API endpoints:
#management ip1: 120.109.255.241
#management ip2: 120.109.255.242
#need to run same code twice to write into 2 management machines

#step 3.1: login and save cookie to get token
#login endpoint:
curl --insecure -c "aruba-cookie" -d "username=forapi&password=ApIG1Ts@025)40*" https://120.109.255.241:4343/v1/api/login

correct response:
{"_global_result": {"status":"0", "status_str": "You've logged in successfully.", "UIDARUBA":"MzlmYTJhNDctODNiMy00Mjk1LWEzMGYtZGRj", "X-CSRF-Token":"NjllMjJlODUtZWQxNS00YWE2LTgyNWEtYjVi"}}
token will expire every 15 minutes.

#step 3.2:
use cookie(contains session data), UIDARUBA and "X-CSRF-Token" to access api endponts
base_url: https://120.109.255.241:4343/v1/configuration/
post /object/blmgr_blacklist_client_add
post /object/blmgr_blacklist_client_remove
post /object/blmgr_blacklist_clients_purge

cookie example:
"
# Netscape HTTP Cookie File
# https://curl.se/docs/http-cookies.html
# This file was generated by libcurl! Edit at your own risk.
120.109.255.241	FALSE	/	TRUE	0	SESSION	MmRhYTI5YjAtMzExNi00OTA1LTg1ZjgtMTk3
"
#use java cookie manager to save cookie
#can only write 1 value in every calling

example:
curl -s -k -X POST   -b "aruba-cookie"   -H "Content-Type: application/json"   -H "Accept: application/json"   -H "X-CSRF-Token: NjllMjJlODUtZWQxNS00YWE2LTgyNWEtYjVi"   -d '{"client-mac":"28:C2:DD:84:A4:AD"}'   "https://120.109.255.241:4343/v1/configuration/object/blmgr_blacklist_client_add?config_path=%2Fmd"

correct response:
{
  "blmgr_blacklist_client_add": {
    "client-mac": "28:C2:DD:84:A4:AD", 
    "_result": {
      "status": 0, 
      "status_str": "Success"
    }
  }, 
  "_global_result": {
    "status": 0, 
    "status_str": "Success", 
    "_pending": false
  }
}


#purge blacklist 
post /object/blmgr_blacklist_clients_purge
example:
curl -X POST --header "Content-Type: application/json" --header "Accept: application/json" --header "X-CSRF-Token: ZjM3NjQ2MGQtMmI4OS00YTFjLTlmNTctZDgz" -d "{}" "https://120.109.255.241:4343/v1/configuration/object/blmgr_blacklist_clients_purge?config_path=%2Fmd"
