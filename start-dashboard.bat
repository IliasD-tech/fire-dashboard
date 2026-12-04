@echo off
title Fire TV Dashboard server
cd /d "%~dp0"
echo Dashboard running on port 8080.
echo On the Fire TV, open the Silk browser and go to http://IPADDRESS:8080
echo Find IPADDRESS by running ipconfig in a Command Prompt (IPv4 Address).
echo Keep this window open. Close it to stop the server.
py -m http.server 8080 --bind 0.0.0.0
if errorlevel 1 python -m http.server 8080 --bind 0.0.0.0
pause
