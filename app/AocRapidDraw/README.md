# ✍️ AOC RapidDraw (`AocRapidDraw`) 사용 설명서

> **버전 / 패키지**: `v0.2-mvp` (`io.github.zlkiki.aocrapiddraw`)  
> **지원 기기**: **AOC 10W1D (`YXZL01`)** 및 동일 펌웨어(`wetao` Android 11) E-Ink 태블릿  
> **루팅 필요 여부**: **불필요 (순정 기기 그대로 설치 가능)**  
> **바로 다운로드**: [**`AocRapidDraw-v0.2-mvp.apk` (`~74 KB`)**](https://github.com/zlkiki/AOC-10W1D-DSU-Root/releases/download/rapiddraw-v0.2-mvp/AocRapidDraw-v0.2-mvp.apk) ([릴리즈 페이지](https://github.com/zlkiki/AOC-10W1D-DSU-Root/releases/tag/rapiddraw-v0.2-mvp))

---

## 1. 📌 이 앱은 무엇인가요? (쉬운 설명)

AOC 10W1D는 기본으로 들어 있는 노트 앱에서는 펜이 바로바로 따라오지만, Play 스토어 등에서 따로 설치한 **Microsoft OneNote, Saber, Nebo, Obsidian** 같은 일반 필기 앱에서는 펜을 긋고 **잠깐 뒤에 선이 뒤늦게 나타나는 현상(지연)**이 생겨 필기하기가 어렵습니다.

**AOC RapidDraw**는 이 문제를 해결해 주는 보조 앱입니다:
- 원하는 필기 앱(예: OneNote, Saber)을 열면 그 위에 **눈에 보이지 않는 초고속 투명 필기판**을 살짝 덧댑니다.
- 펜이 화면에 닿는 순간 **0.02초 수준으로 검은 임시 선을 먼저 그려주어** 종이에 쓰는 것처럼 즉시 선이 따라옵니다.
- 잠깐 펜을 떼거나 화면을 스크롤하면 임시 선은 조용히 사라지고, 그사이 원래 필기 앱이 그려둔 **진짜 선(선택한 색상·형광펜·굵기)으로 자연스럽게 이어집니다.**
- **루팅(Magisk)이나 시스템 개조 없이** 순정 기기에 일반 앱처럼 설치해서 바로 쓸 수 있습니다.

---

## 2. 📥 다운로드 및 설치 방법 (왕초보 단계별 안내)

### 1단계. APK 설치 파일 다운로드
- **다운로드 링크**: [**AocRapidDraw-v0.2-mvp.apk 내려받기**](https://github.com/zlkiki/AOC-10W1D-DSU-Root/releases/download/rapiddraw-v0.2-mvp/AocRapidDraw-v0.2-mvp.apk) (`74,283 bytes`)
- *(또는 저장소 우측 **Releases** → **`AocRapidDraw v0.2-mvp`** → `AocRapidDraw-v0.2-mvp.apk` 클릭)*

### 2단계. 태블릿에 앱 설치하기
아래 두 가지 방법 중 편한 쪽 한 가지만 선택하세요.

- **방법 A — PC 없이 태블릿에서 바로 설치 (가장 쉬움)**
  1. AOC 10W1D 태블릿의 웹 브라우저(크롬 등)로 위 다운로드 링크를 눌러 `.apk` 파일을 받습니다.
  2. 상단 다운로드 완료 알림을 누르거나, 파일 관리자 앱에서 **`Download` 폴더 안의 `AocRapidDraw-v0.2-mvp.apk`**를 터치합니다.
  3. *"출처를 알 수 없는 앱 설치"* 안내가 나오면 **허용**을 켜고 **[설치]**를 누릅니다.

- **방법 B — PC에서 USB/무선 ADB로 설치 (개발자 옵션이 켜져 있는 경우)**
  ```powershell
  adb install -r AocRapidDraw-v0.2-mvp.apk
  ```

### 3단계. 처음 1회 필수 권한 2개 켜기
앱을 처음 실행하면 맨 위에 **[필수 권한 설정]** 카드가 보입니다. 버튼 2개를 위에서부터 순서대로 눌러 허용해 주세요.

1. **[1. 다른 앱 위에 표시 권한 허용]** 터치 ➔ 목록에서 `AOC RapidDraw` 찾아 스위치 **ON**.
2. **[2. 접근성 서비스 켜기]** 터치 ➔ 목록에서 **`AOC RapidDraw 자동활성·스크롤감지`** 선택 ➔ 스위치 **ON** (확인 팝업 시 허용).

<details>
<summary>💡 만약 순정 설정 화면에서 접근성 메뉴가 잘 안 열릴 때 (PC ADB 한 줄 해결)</summary>

PC와 태블릿이 ADB로 연결된 상태에서 아래 3줄을 그대로 복사해 실행하면 두 권한이 즉시 켜집니다(루팅 불필요):
```powershell
adb shell appops set io.github.zlkiki.aocrapiddraw SYSTEM_ALERT_WINDOW allow
adb shell settings put secure accessibility_enabled 1
adb shell settings put secure enabled_accessibility_services io.github.zlkiki.aocrapiddraw/io.github.zlkiki.aocrapiddraw.RapidDrawAccessibilityService
```
</details>

### 4단계. 쓸 필기 앱 등록 및 글씨 쓰는 영역 맞추기 (앱별 1회만)
1. **앱 추가**: 기본으로 **OneNote**가 등록되어 있습니다. 다른 앱(Saber, Nebo, Xodo, Obsidian 등)도 쓰려면 **[+ 앱 추가]** 버튼을 눌러 목록에서 선택하세요.
2. **필기 허용 구역 맞추기 (중요)**: 위쪽 도구 모음(메뉴 버튼)을 펜으로 누를 때는 검은 임시 선이 뜨지 않도록, 흰 종이 부분만 영역으로 지정해 둡니다.
   - 앱 카드에서 **[앱 열고 구역 설정]**을 누릅니다.
   - 해당 필기 앱이 열리면서 화면에 반투명 조절 상자가 뜹니다.
   - 테두리 중앙의 **흰/검정 손잡이를 드래그**하거나 가운데 패널의 **상단/하단/좌/우 버튼**(`간격 10px / 20px / 50px` 전환 가능)으로 상단 툴바 바로 아래까지 테두리를 맞춥니다.
   - **[저장 및 적용]**을 누르면 그 앱 전용 설정으로 자동 저장됩니다.

> 이제 끝났습니다! 등록해 둔 필기 앱을 열면 **자동으로 초저지연 필기가 켜지고**, 홈 화면이나 다른 앱으로 나가면 자동으로 꺼집니다.

---

## 3. 🛠️ 일상 사용법 및 세부 설정

### 3.1. 앱별 필기 · 지우기 설정
등록한 필기 앱마다 따로 값을 저장해 쓸 수 있습니다:
- **OSD 임시 선 굵기**: `0.3` / `0.6` / `1.2` / `2.5` / `5.0` 프리셋 및 `-0.2` / `+0.2` 미세 조절.
- **펜 타입**: `볼펜(고정)` ↔ `필압 연동`.
- **임시 선 지우는 방식**:
  - `연속 유휴` *(기본 권장)*: 필기를 멈춘 뒤 지정 시간(`500 / 700 / 900 / 1300 ms`)이 지나면 임시 선을 지우고 원래 앱 선으로 바통을 넘깁니다.
  - `최대 2초 상한` / `최대 3초 상한`: 쉬지 않고 길게 계속 쓸 때도 일정 시간마다 한 번씩 임시 선을 비워 화면 잔상이 쌓이지 않게 합니다.
- **스크롤 즉시 소거**: `ON`으로 두면 손가락으로 화면을 스크롤하는 순간 기다리지 않고 즉시 임시 선을 비웁니다.
- **화면 방향 (`회전`)**: `자동`(세로/가로 자동 맞춤) 또는 수동 고정.

### 3.2. 상단 알림창 빠른 버튼
필기 앱 사용 중 화면 맨 위를 쓸어내려 알림창을 열면 3가지 버튼이 항상 떠 있습니다:
- **`[구역설정]`**: 지금 보고 있는 화면 위에서 바로 필기 영역 다시 조절하기
- **`[즉시비우기]`**: 화면에 남은 검은 임시 선 즉시 지우기
- **`[종료]`**: 오버레이 서비스 완전히 끄기

---

## 4. ⚠️ 사용 전 알아둘 점 (구조적 한계)

- **임시 선은 항상 1비트 검은색**: 필기 앱에서 빨간펜이나 노란 형광펜을 선택했더라도, 펜이 움직이는 직후 ~0.9초 동안 보이는 임시 선은 검은색으로 표시되었다가 소거되면서 실제 색상으로 바뀝니다.
- **지우개 사용 시 빠른 소거**: 와콤 펜의 사이드 버튼이나 뒤쪽 지우개를 대면 소거 지연 시간을 최대 `300ms`로 줄여 지우개 자국이 덜 남게 처리합니다.
- **한 획씩 개별 시간차 소거 미지원**: 시스템 하드웨어 오버레이가 화면 전체의 단일 비트맵만 사용하므로, 먼저 그은 획만 따로 먼저 지우는 기능은 지원되지 않습니다.
- **타사 E-Ink 기기 사용 불가**: 본 앱은 AOC 10W1D(`YXZL01` / `wetao`) 순정 펌웨어에 들어 있는 전용 모듈을 사용하므로 삼성 갤럭시 탭, Onyx Boox, 크레마 등 다른 기기에서는 동작하지 않습니다.

---

## 5. 🔬 동작 원리 상세 (기술 참고용)

> 일반 사용자는 읽지 않으셔도 앱 사용에 전혀 지장이 없습니다. 동작 구조가 궁금한 개발자·엔지니어를 위한 기술 요약입니다.

Microsoft OneNote, Nebo, Saber, Obsidian 등 일반 서드파티 앱을 AOC 10W1D에서 실행하면, Android 표준 그래픽 파이프라인(`View → SurfaceFlinger → HWC`)과 느린 E-Ink 파형(`PART_GC16` ~468ms)을 거치기 때문에 필기 레이턴시가 극심해 실사용이 어렵습니다.

**AOC RapidDraw**는 외부 필기 앱의 소스코드를 전혀 수정하지 않고 아래 3단계 구조로 초저지연 필기감을 구현합니다:

1. **비터치 투명 오버레이 (`FLAG_NOT_TOUCHABLE | FLAG_NOT_FOCUSABLE`)**:
   - 외부 앱 위에 투명한 1px 오버레이 윈도우를 띄우지만 포커스나 터치 이벤트를 가로채지 않으므로, 모든 펜·손가락 입력은 **100% 아래쪽 실제 앱으로 통과**합니다.
2. **비독점 커널 EMR 동시 수신 (`/system/lib64/libwetao3.so`)**:
   - 기기 순정 펌웨어의 `/system/etc/public.libraries.txt`에 공개 라이브러리로 등록된 `/system/lib64/libwetao3.so`를 런타임 JNI 브리지(`com.wetao.note.WetaoNoteNative`)로 호출합니다.
   - SELinux 정책상 일반 앱(`untrusted_app`)도 `/dev/input`과 `/dev/ebc` 접근이 허용되어 있어 `su` 루팅 권한이 필요 없습니다.
   - `EVIOCGRAB` 독점 점유 없이 `/dev/input` Wacom EMR 좌표를 동시에 읽어 `/dev/ebc` 하드웨어 OSD 오버레이에 **15~25ms급 임시 잉크**를 즉시 렌더링합니다. *(제조사 바이너리 `.so`는 본 저장소에 포함하지 않습니다.)*
3. **자동 소거 및 인계 (`native_clear`)**:
   - `AccessibilityService`로 포그라운드 앱 전환을 감지해 자동 활성/대기하며, 필기 유휴 타이머 경과, 최대 상한 타이머 도달, 또는 외부 앱의 스크롤 이벤트(`TYPE_VIEW_SCROLLED`) 감지 시 OSD 비트맵만 비워 뒤따라 렌더링된 외부 앱의 실제 잉크로 화면을 인계합니다.

---

## 6. 🔧 PC에서 소스코드로 직접 빌드하기 (`build.py`)

Gradle 없이 JDK + Android SDK(`platforms/android-30`, `build-tools/34.0.0` 또는 `35.0.0`)만으로 즉시 빌드할 수 있습니다:

```powershell
python build.py
# 산출물: out/AocRapidDraw.apk
```

---

## 7. English Summary

**AOC RapidDraw (`io.github.zlkiki.aocrapiddraw`)** brings **no-root, low-latency (~15–25 ms) E-Ink handwriting** to third-party Android note apps (OneNote, Saber, Nebo, Obsidian, Xodo, etc.) on **AOC 10W1D (`YXZL01`)** and compatible Viwoods (`wetao`) Android 11 tablets.

- **Quick Start for End Users (No Root Required)**:
  1. Download [`AocRapidDraw-v0.2-mvp.apk`](https://github.com/zlkiki/AOC-10W1D-DSU-Root/releases/download/rapiddraw-v0.2-mvp/AocRapidDraw-v0.2-mvp.apk) (~74 KB) on your tablet or PC (`adb install -r AocRapidDraw-v0.2-mvp.apk`).
  2. Open the app and grant the 2 required permissions shown at the top (**Display over other apps** and **Accessibility service**).
  3. Add your target note-taking app, tap **[앱 열고 구역 설정]** to frame the writing canvas below the toolbar, and tap save. Rapid ink will now engage automatically whenever you open that app.
- **How It Works (Technical)**: Runs a non-touchable/non-focusable pass-through overlay while calling the stock system's `/system/lib64/libwetao3.so` (already exposed via `public.libraries.txt` to `untrusted_app`) to read Wacom EMR input non-exclusively (without `EVIOCGRAB`) and draw 15–25 ms temporary strokes directly onto `/dev/ebc`, clearing automatically on idle timeout or `TYPE_VIEW_SCROLLED`. No vendor `.so` binary is bundled.
- **Build**: Run `python build.py` with JDK + Android SDK (`android-30`, `build-tools 34/35`), no Gradle required.
