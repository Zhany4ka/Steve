#!/bin/bash

# Launch the Forge development client with Java 17.
set -e
cd "$(dirname "$0")"

if [[ -z ${JAVA_HOME:-} && -x "$PWD/jdk-17.0.2.jdk/Contents/Home/bin/java" ]]; then
    export JAVA_HOME="$PWD/jdk-17.0.2.jdk/Contents/Home"
fi

if [[ -n ${JAVA_HOME:-} ]]; then
    java_command="$JAVA_HOME/bin/java"
else
    java_command=java
fi

if ! java_version=$("$java_command" -version 2>&1); then
    printf '%s\n' 'Java was not found. Set JAVA_HOME or add Java 17 to PATH.' >&2
    exit 1
fi
if ! [[ "$java_version" =~ version\ \"17([.\-]|\") ]]; then
    printf '%s\n' 'Steve requires Java 17. Set JAVA_HOME to a Java 17 installation.' >&2
    exit 1
fi

printf '%s\n' 'Starting the Forge development client. The first run may download assets.'
exec bash ./gradlew runClient --no-daemon "$@"
