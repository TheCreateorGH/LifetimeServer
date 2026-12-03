screen -dmS testserver
screen -S testserver -X stuff "cd /root/testserver^M"
screen -S testserver -X stuff "java -jar paper-26.3-183.jar^M"