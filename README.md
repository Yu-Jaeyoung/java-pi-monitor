# Pi Monitor

Raspberry Pi의 CPU 온도를 읽고 상태를 판정해 HTTP JSON API로 제공하는 Java 애플리케이션입니다.

개발 환경에서는 고정 온도로 바로 실행할 수 있고, Raspberry Pi에서는 Linux thermal 파일을 읽도록 전환할 수 있습니다.

## 프로젝트 목적

이 저장소는 학생들에게 제시할 **Java · Test · Docker 종합 미션**을 설계하기 위해 전체 과정을 미리 구현하고 검증한 예제 프로젝트입니다.

- 학생용 요구사항과 단계별 과제는 [STUDENT_MISSION.md](STUDENT_MISSION.md)에서 확인할 수 있습니다.
- 현재 코드는 미션의 주요 흐름이 실제로 동작하는지 확인한 사전 시연 결과입니다.
- 학생은 미션 문서를 따라 온도 판정, 테스트, HTTP API, Docker, Raspberry Pi 연동을 단계적으로 구현할 수 있습니다.

## 한눈에 보기

| 항목 | 내용 |
| --- | --- |
| 런타임 | Java 17 |
| 빌드 | Gradle Wrapper |
| 테스트 | JUnit 6 |
| API | `http://localhost:8080/status` |
| 기본 모드 | 고정 온도 `72.5°C` |
| Raspberry Pi 모드 | thermal 파일의 밀리도 값을 섭씨로 변환 |
| 배포 | 실행 가능한 JAR, Docker, Docker Compose |

## 동작 흐름

```mermaid
flowchart LR
    A[TemperatureReader] --> B[TemperatureEvaluator]
    B --> C[StatusHandler]
    C --> D[GET /status JSON]
    E[FixedTemperatureReader] --> A
    F[LinuxTemperatureReader] --> A
```

1. `TemperatureReader`가 CPU 온도를 읽습니다.
2. `TemperatureEvaluator`가 온도 구간에 따라 시스템 상태를 판정합니다.
3. `StatusHandler`가 온도와 상태를 JSON으로 반환합니다.

### 상태 판정 기준

| 온도 | 상태 |
| --- | --- |
| `60°C` 미만 | `NORMAL` |
| `60°C` 이상, `80°C` 미만 | `WARNING` |
| `80°C` 이상 | `CRITICAL` |

## 사전 시연에서 검증한 작업

| 구분 | 작업 내용 |
| --- | --- |
| 프로젝트 기반 | Java 17 Toolchain과 Gradle Wrapper 구성 |
| 온도 판정 | `NORMAL`, `WARNING`, `CRITICAL` 상태와 임계값 로직 구현 |
| 테스트 | 59.9, 60.0, 79.9, 80.0°C 경계값 테스트 추가 |
| 입력 추상화 | `TemperatureReader` 인터페이스와 고정 온도 구현체 추가 |
| Linux 지원 | thermal 파일의 밀리도 값을 읽는 `LinuxTemperatureReader` 구현 |
| 실행 모드 | 환경변수로 고정 온도와 Linux 입력 모드 전환 |
| HTTP API | JDK 내장 HTTP 서버와 `/status` JSON 응답 구현 |
| 패키징 | `Main-Class`가 지정된 실행 가능한 JAR 구성 |
| 컨테이너 | Java 17 기반 Dockerfile과 Compose 서비스 구성 |

## 로컬 실행

### 요구 사항

- Java 17
- 별도의 Gradle 설치는 필요하지 않습니다.

### 실행

```bash
./gradlew build
java -jar build/libs/pi-monitor.jar
```

기본값은 `fixed` 모드이며 `72.5°C`를 사용합니다.

다른 터미널에서 상태를 확인합니다.

```bash
curl http://localhost:8080/status
```

응답 예시:

```json
{
  "temperature": 72.5,
  "status": "WARNING"
}
```

## Raspberry Pi에서 실행

Raspberry Pi의 일반적인 CPU thermal 파일은 `/sys/class/thermal/thermal_zone0/temp`이며, 값은 밀리도 단위입니다. 예를 들어 `72500`은 `72.5°C`로 변환됩니다.

`compose.yaml`에서 아래 설정의 주석을 해제합니다.

```yaml
environment:
  TEMPERATURE_MODE: linux
  TEMPERATURE_PATH: /host/thermal/temp

volumes:
  - /sys/class/thermal/thermal_zone0/temp:/host/thermal/temp:ro
```

JAR을 먼저 생성한 뒤 Compose로 실행합니다. Dockerfile은 로컬의 `build/libs/pi-monitor.jar`를 이미지에 복사합니다.

```bash
./gradlew build
docker compose up --build
```

종료할 때는 다음 명령을 사용합니다.

```bash
docker compose down
```

## 환경변수

| 이름 | 기본값 | 설명 |
| --- | --- | --- |
| `TEMPERATURE_MODE` | `fixed` | `linux`이면 thermal 파일을 읽고, 그 외에는 고정 온도를 사용합니다. |
| `TEMPERATURE_PATH` | `/host/thermal/temp` | Linux 모드에서 읽을 thermal 파일 경로입니다. |

## 테스트와 검증

테스트만 실행:

```bash
./gradlew test
```

테스트를 포함한 전체 빌드:

```bash
./gradlew build
```

Compose 설정 검증:

```bash
docker compose config --quiet
```

## 프로젝트 구조

```text
.
├── README.md
├── STUDENT_MISSION.md
├── Dockerfile
├── compose.yaml
├── build.gradle
├── gradlew
├── gradle/wrapper/
└── src/
    ├── main/java/
    │   ├── Main.java
    │   ├── TemperatureReader.java
    │   ├── FixedTemperatureReader.java
    │   ├── LinuxTemperatureReader.java
    │   ├── TemperatureEvaluator.java
    │   ├── SystemStatus.java
    │   └── StatusHandler.java
    └── test/java/
        └── TemperatureEvaluatorTest.java
```

## 현재 범위

- HTTP 서버 포트는 `8080`으로 고정되어 있습니다.
- 개발용 고정 온도는 `72.5°C`입니다.
- 자동화 테스트는 현재 온도 상태 판정의 경계값을 검증합니다.
- Linux 모드에서는 지정한 thermal 파일을 읽을 수 있어야 합니다.
