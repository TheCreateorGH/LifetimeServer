./gradlew build
find . -maxdepth 1 -type f -name 'LifetimeServer-*.jar' ! -name 'LifetimeServer-*-all.jar' -exec cp -v {} /destination/dir/ \;
