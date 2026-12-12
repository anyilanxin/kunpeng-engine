FROM reg.mini.dev/1212/openjre-base:v26.0.2-dev

# If the hardened base image above is not available, any public JRE 26 base image works
#FROM eclipse-temurin:26-jre

VOLUME /tmp

WORKDIR /

# Switch to root to allow setting up our own user and dirs
USER 0

# The /opt/app holds the connector bundle application, and /opt/custom is used to mount
# additional connectors, secret providers, or other jars onto the classpath
RUN mkdir /opt/app && mkdir /opt/custom

COPY start.sh /start.sh
RUN chmod +x /start.sh

# Copy the bundle application from the local build (run
# ./gradlew :connector:application:connector-bundle-application:bootJar first)
COPY build/libs/orcheng-connector-bundle-application*.jar /opt/app/

# Create an unprivileged user / group and switch to that user
RUN addgroup --gid 1001 connector && adduser -S -G connector -u 1001 --no-create-home connector
USER 1001:1001

# Use entry point to allow downstream images to add JVM arguments using CMD
ENV HEALTHCHECK_URL=http://localhost:8080/actuator/health/readiness

HEALTHCHECK --interval=30s --timeout=5s --retries=5 --start-period=30s \
  CMD ["java", "-cp", "/opt/app/*", "-Dloader.main=com.anyilanxin.connector.bundle.healthcheck.HealthCheckCommand", "org.springframework.boot.loader.launch.PropertiesLauncher"]

ENTRYPOINT ["/start.sh"]
