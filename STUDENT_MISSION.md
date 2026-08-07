# 학생 미션: Java · Test · Docker 종합 실습

## Raspberry Pi CPU Temperature Monitor

## 목표

Java로 CPU 온도 상태를 판단하는 프로그램을 작성하고 JUnit으로 검증합니다.

이후 HTTP API와 Docker를 적용하여 Raspberry Pi Ubuntu에서 실제 CPU 온도를 조회합니다.

### 최종 조건

* Raspberry Pi에서 `/status` 요청이 정상적으로 동작한다.
* 같은 네트워크에 연결된 다른 기기에서도 Raspberry Pi의 `/status`에 접근할 수 있다.
* 실제 Raspberry Pi의 CPU 온도와 상태가 반환된다.

---

# Mission 1. Gradle 프로젝트 설정

프로젝트명:

```text
java-pi-monitor
```

`settings.gradle`

```gradle
rootProject.name = 'java-pi-monitor'
```

`build.gradle`

```gradle
plugins {
    id 'java'
}

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

dependencies {
    testImplementation 'org.junit.jupiter:junit-jupiter:6.1.1'
    testRuntimeOnly 'org.junit.platform:junit-platform-launcher:6.1.1'
}

test {
    useJUnitPlatform()
}

jar {
    archiveFileName = 'java-pi-monitor.jar'

    manifest {
        attributes(
            'Main-Class': 'Main'
        )
    }
}
```

확인:

```bash
./gradlew build
```

---

# Mission 2. CPU 상태 정의

다음 기준으로 CPU 상태를 구분합니다.

|          CPU 온도 | 상태         |
| --------------: | ---------- |
|         60°C 미만 | `NORMAL`   |
| 60°C 이상 80°C 미만 | `WARNING`  |
|         80°C 이상 | `CRITICAL` |

다음 형태로 사용할 수 있도록 구현합니다.

```java
SystemStatus.NORMAL
SystemStatus.WARNING
SystemStatus.CRITICAL
```

---

# Mission 3. 상태 판정 로직 구현

`TemperatureEvaluator`를 구현합니다.

```java
public SystemStatus evaluate(double temperature) {
    // 직접 구현
}
```

동작 예:

```text
72.5
 ↓
TemperatureEvaluator
 ↓
WARNING
```

`TemperatureEvaluator`에서는 CPU 온도를 직접 읽지 않습니다.

---

# Mission 4. JUnit Test 작성

파일:

```text
src/test/java/TemperatureEvaluatorTest.java
```

기본 구조:

```java
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TemperatureEvaluatorTest {

    private final TemperatureEvaluator evaluator =
            new TemperatureEvaluator();

    @Test
    void temperature50ShouldBeNormal() {
        // given

        // when

        // then
    }
}
```

다음 **7개 Test를 반드시 작성합니다.**

|     입력 | 기대 결과      | 검증 내용          |
| -----: | ---------- | -------------- |
| `50.0` | `NORMAL`   | 일반적인 정상 값      |
| `59.9` | `NORMAL`   | 60°C 직전        |
| `60.0` | `WARNING`  | WARNING 시작 경계  |
| `70.0` | `WARNING`  | 일반적인 경고 값      |
| `79.9` | `WARNING`  | 80°C 직전        |
| `80.0` | `CRITICAL` | CRITICAL 시작 경계 |
| `90.0` | `CRITICAL` | 일반적인 위험 값      |

특히 다음 경계값을 확인합니다.

```text
59.9 → NORMAL
60.0 → WARNING

79.9 → WARNING
80.0 → CRITICAL
```

실행:

```bash
./gradlew test
```

### 추가 실험

`TemperatureEvaluator`의 조건을 일부러 잘못 변경합니다.

예:

```java
temperature > 80
```

Test를 실행하고 어떤 Test가 실패하는지 확인한 뒤 다시 수정합니다.

---

# Mission 5. TemperatureReader 분리

온도를 가져오는 역할을 분리합니다.

```java
public interface TemperatureReader {

    double read();
}
```

구조:

```text
TemperatureReader
       ↓
    double
       ↓
TemperatureEvaluator
```

---

# Mission 6. macOS 개발용 Reader

macOS에서는 고정된 온도를 사용합니다.

```java
public class FixedTemperatureReader implements TemperatureReader {

    private final double temperature;

    public FixedTemperatureReader(double temperature) {
        this.temperature = temperature;
    }

    @Override
    public double read() {
        return temperature;
    }
}
```

사용:

```java
TemperatureReader reader =
        new FixedTemperatureReader(72.5);
```

---

# Mission 7. HTTP API 구현

HTTP 및 REST API 관련 코드는 아래 내용을 사용합니다.

구현 API:

```http
GET /status
```

응답 예:

```json
{
  "temperature": 72.5,
  "status": "WARNING"
}
```

## `StatusHandler.java`

```java
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class StatusHandler implements HttpHandler {

    private final TemperatureReader reader;
    private final TemperatureEvaluator evaluator;

    public StatusHandler(
            TemperatureReader reader,
            TemperatureEvaluator evaluator
    ) {
        this.reader = reader;
        this.evaluator = evaluator;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {

        double temperature = reader.read();

        SystemStatus status =
                evaluator.evaluate(temperature);

        String response = """
                {
                  "temperature": %.1f,
                  "status": "%s"
                }
                """.formatted(temperature, status);

        byte[] responseBytes =
                response.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders()
                .set(
                        "Content-Type",
                        "application/json; charset=UTF-8"
                );

        exchange.sendResponseHeaders(
                200,
                responseBytes.length
        );

        try (OutputStream output =
                     exchange.getResponseBody()) {

            output.write(responseBytes);
        }
    }
}
```

---

# Mission 8. HTTP Server 실행

`Main.java`

```java
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;

public class Main {

    public static void main(String[] args) throws IOException {

        TemperatureReader reader =
                new FixedTemperatureReader(72.5);

        TemperatureEvaluator evaluator =
                new TemperatureEvaluator();

        HttpServer server =
                HttpServer.create(
                        new InetSocketAddress(8080),
                        0
                );

        server.createContext(
                "/status",
                new StatusHandler(reader, evaluator)
        );

        server.start();

        System.out.println(
                "Server started: http://localhost:8080"
        );
    }
}
```

실행 후 `/status` 응답을 확인합니다.

---

# Mission 9. JAR Build

```bash
./gradlew clean build
```

생성 파일:

```text
build/libs/java-pi-monitor.jar
```

실행:

```bash
java -jar build/libs/java-pi-monitor.jar
```

`/status`가 정상적으로 동작하는지 확인합니다.

---

# Mission 10. Dockerfile 작성

프로젝트 루트에 `Dockerfile`을 작성합니다.

```dockerfile
FROM eclipse-temurin:17-jre-jammy

WORKDIR /app

COPY build/libs/java-pi-monitor.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
```

---

# Mission 11. macOS Docker Compose

`compose.yaml`

```yaml
services:
  pi-monitor:
    build:
      context: .
      dockerfile: Dockerfile

    container_name: pi-monitor

    ports:
      - "8080:8080"

    environment:
      TEMPERATURE_MODE: fixed
```

실행:

```bash
./gradlew clean build
docker compose up -d --build
```

확인:

```bash
docker compose ps
```

`/status`가 정상적으로 동작하는지 확인합니다.

종료:

```bash
docker compose down
```

---

# Mission 12. Raspberry Pi 준비

Raspberry Pi Ubuntu에서 다음 환경을 직접 구성합니다.

### Hint 1

Docker 설치

필요 환경:

```text
Docker
Docker Compose
```

### Hint 2

mise 설치 후 Java 17 설정

필요 환경:

```text
mise
Java 17
Gradle 프로젝트 실행 환경
```

설치 방법은 직접 확인하여 진행합니다.

---

# Mission 13. Raspberry Pi CPU 온도 확인

Raspberry Pi에서 CPU 온도 정보를 확인합니다.

```bash
cat /sys/class/thermal/thermal_zone0/temp
```

예:

```text
48750
```

이는:

```text
48.750°C
```

를 의미합니다.

---

# Mission 14. LinuxTemperatureReader 구현

다음 구현체를 추가합니다.

```java
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class LinuxTemperatureReader
        implements TemperatureReader {

    private final Path temperaturePath;

    public LinuxTemperatureReader(String path) {
        this.temperaturePath = Path.of(path);
    }

    @Override
    public double read() {

        try {

            String value =
                    Files.readString(temperaturePath)
                            .trim();

            double milliCelsius =
                    Double.parseDouble(value);

            return milliCelsius / 1000.0;

        } catch (IOException e) {

            throw new IllegalStateException(
                    "CPU temperature could not be read.",
                    e
            );
        }
    }
}
```

---

# Mission 15. 실행 환경 구분

`Main.java`의 `TemperatureReader` 생성 부분을 변경합니다.

```java
String mode = System.getenv()
        .getOrDefault(
                "TEMPERATURE_MODE",
                "fixed"
        );

TemperatureReader reader;

if ("linux".equalsIgnoreCase(mode)) {

    String temperaturePath =
            System.getenv().getOrDefault(
                    "TEMPERATURE_PATH",
                    "/host/thermal/temp"
            );

    reader = new LinuxTemperatureReader(
            temperaturePath
    );

} else {

    reader = new FixedTemperatureReader(
            72.5
    );
}
```

---

# Mission 16. Raspberry Pi Docker Compose

Raspberry Pi의 `compose.yaml`:

```yaml
services:
  pi-monitor:
    build:
      context: .
      dockerfile: Dockerfile

    container_name: pi-monitor

    ports:
      - "8080:8080"

    environment:
      TEMPERATURE_MODE: linux
      TEMPERATURE_PATH: /host/thermal/temp

    volumes:
      - /sys/class/thermal/thermal_zone0/temp:/host/thermal/temp:ro
```

---

# Mission 17. Raspberry Pi 최종 실행

Build:

```bash
./gradlew clean build
```

실행:

```bash
docker compose up -d --build
```

확인:

```bash
docker compose ps
```

다음을 모두 확인합니다.

* 실제 Raspberry Pi CPU 온도가 `/status`에 반환되는가?
* 온도에 맞는 상태가 반환되는가?
* Raspberry Pi 내부에서 `/status`에 접근할 수 있는가?
* 같은 네트워크에 연결된 다른 기기에서도 Raspberry Pi의 `/status`에 접근할 수 있는가?

---

# 추가 Mission. 프로젝트 확장

기본 미션 완료 후 진행합니다.

## 1. 최신 Java 버전 적용

프로젝트의 Java 버전을 **미션 수행 시점의 최신 정식 Java 버전**으로 변경합니다.

변경 후 프로젝트 전체가 정상적으로 동작해야 합니다.

확인:

```bash
./gradlew test
./gradlew clean build
docker compose up -d --build
```

어떤 부분을 변경해야 하는지는 직접 확인하여 적용합니다.

---

## 2. 기능 하나 추가

현재 프로젝트에 원하는 기능을 **최소 1개 직접 추가**합니다.

예:

* 새로운 API
* 새로운 시스템 정보 조회
* CPU 상태 정보 확장
* 온도 기준 설정 기능
* 응답 데이터 추가

조건:

* 기존 기능이 정상적으로 유지되어야 한다.
* 추가한 기능이 실제로 동작해야 한다.
* 필요한 경우 Test를 추가한다.
* Docker 환경에서도 정상적으로 동작해야 한다.

---

# 완료 조건

### Java

* CPU 상태 정의 및 판정 구현
* `TemperatureReader` 분리
* macOS / Raspberry Pi 환경에서 동작

### Test

다음 Test가 모두 통과:

```text
50.0  → NORMAL
59.9  → NORMAL
60.0  → WARNING
70.0  → WARNING
79.9  → WARNING
80.0  → CRITICAL
90.0  → CRITICAL
```

### HTTP

* `/status`에서 온도와 상태 반환

### Docker

* Dockerfile 구성
* Docker Compose 실행 성공
* `8080` 포트를 통해 API 접근 가능

### Raspberry Pi

* Docker 환경 직접 구성
* mise 및 Java 환경 직접 구성
* 실제 CPU 온도 조회
* 실제 온도를 Container에서 사용
* 같은 네트워크의 다른 기기에서 `/status` 접근 가능
