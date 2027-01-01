FROM alpine:3.25.1

RUN apk --no-cache add binutils openjdk17-jdk openjdk17-jmods
RUN /usr/lib/jvm/java-17-openjdk/bin/jlink \
    --add-modules \
        java.base,java.desktop,java.naming,java.sql,java.management,java.instrument,jdk.crypto.ec,jdk.net,jdk.unsupported \
    --compress 2 --strip-debug --no-header-files --no-man-pages \
    --output "/judgels/java"


FROM alpine:3.25.1

ENV JAVA_HOME=/judgels/java
ENV PATH="$PATH:$JAVA_HOME/bin"
COPY --from=0 "$JAVA_HOME" "$JAVA_HOME"

RUN addgroup -S judgels && adduser -S -g judgels judgels
RUN apk add --no-cache bash procps

USER judgels

WORKDIR /judgels/server

EXPOSE 9101 9111

ARG VCS_REF

LABEL org.opencontainers.image.title judgels/server
LABEL org.opencontainers.image.source https://github.com/ia-toki/judgels
LABEL org.opencontainers.image.revision $VCS_REF

COPY build/distributions .

ENTRYPOINT ["./init.sh"]
CMD ["server"]
