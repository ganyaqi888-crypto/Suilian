#!/system/bin/sh
umask 077
exec > /data/local/tmp/sltest104.out 2>&1
echo ready
for i in $(seq 1 150); do
 if [ -e /sys/class/net/tun0 ] || grep -q 'tun0:' /proc/net/dev; then break; fi
 sleep 2
done
if ! grep -q 'tun0:' /proc/net/dev; then echo no-tun;exit;fi
probe(){
 echo "$1 $(date +%T)"
 curl -4 -sS -o /dev/null -w 'https=%{http_code} dns=%{time_namelookup} tcp=%{time_connect} tls=%{time_appconnect}\n' --max-time 6 "$2"
}
for j in 1 2 3;do
 grep -q 'tun0:' /proc/net/dev || break
 date +%T
 echo "wireless=$(settings get global adb_wifi_enabled)"
 dumpsys connectivity | grep 'NetworkAgentInfo.*CELLULAR' | head -1 | grep -oE 'CELLULAR|VALIDATED|INTERNET|NOT_SUSPENDED'
 probe plainip https://1.1.1.1/ &
 probe domestic https://www.baidu.com/ &
 probe overseas https://www.gstatic.com/generate_204 &
 curl -4 -fsS --max-time 6 https://api.ipify.org &
 wait
 echo
 logcat -d -s Suilian:I | grep -E 'Suilian : ' | tail -12 | cut -c 1-120
 sleep 7
done
echo finished
