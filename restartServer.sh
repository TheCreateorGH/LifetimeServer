screen -S testserver -X stuff "stop^M"
sleep 30
screen -S testserver -X stuff "java -jar paper-26.3-183.jar^M"