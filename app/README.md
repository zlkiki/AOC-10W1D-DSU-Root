# AOC 10W1D 전용 온디바이스 앱 모음 (`app/`)

이 디렉토리는 AOC 10W1D (`YXZL01` / RK3566 / Android 11) 환경에서 Gradle 없이 순수 Java + Android SDK만으로 빌드할 수 있는 온디바이스 앱 소스코드를 제공합니다.

| 앱 | 패키지 ID | 루팅 필요 | 주요 기능 | APK 다운로드 |
| :--- | :--- | :---: | :--- | :--- |
| **[EinkScreens (`v1.2`)](./EinkScreens/README.md)** | `io.github.zlkiki.einkscreens` | 필요 (Magisk) | 슬립·종료·부팅 로고·부팅 애니메이션·충전 화면 5종 커스텀 및 순정 복원 | [GitHub Releases](https://github.com/zlkiki/AOC-10W1D-DSU-Root/releases/latest) |
| **[AocRapidDraw (`v0.2-mvp`)](./AocRapidDraw/README.md)** | `io.github.zlkiki.aocrapiddraw` | **불필요 (순정 OK)** | OneNote·Saber·Xodo·Obsidian 등 외부 필기 앱 위 Wacom EMR 초저지연(15~25ms) 오버레이 | [GitHub Releases](https://github.com/zlkiki/AOC-10W1D-DSU-Root/releases) |

> 두 앱 모두 [MIT License](../LICENSE)로 배포됩니다.
