screen -dmS testerver
screen -S testserver -X stuff "cd /root/testerver^M"
screen -S testserver -X stuff "java -jar paper-26.3-183.jar^M"