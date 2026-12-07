# ✍️ AOC RapidDraw (`AocRapidDraw`) 사용 설명서 및 기술 안내

> **패키지 ID**: `io.github.zlkiki.aocrapiddraw` (`v0.2-mvp`, 순수 Java / 무-Gradle)  
> **지원 기기**: **AOC 10W1D (`YXZL01`)** 및 `/system/lib64/libwetao3.so`를 내장한 동급 Viwoods(`wetao`) Android 11 E-Ink 단말기  
> **루트 권한 필요 여부**: **불필요 (무루팅 순정 기기에서 동작 가능)**  
> **즉시 설치 APK**: [GitHub Releases](https://github.com/zlkiki/AOC-10W1D-DSU-Root/releases)에서 `AocRapidDraw-v0.2-mvp.apk` (`~74 KB`) 다운로드 (또는 아래 `build.py`로 직접 빌드)

---

## 1. 📌 개요 및 동작 원리

Microsoft OneNote, Nebo, Saber, Obsidian 등 일반 서드파티 앱을 AOC 10W1D에서 실행하면, Android 표준 그래픽 파이프라인(`View → SurfaceFlinger → HWC`)과 느린 E-Ink 파형(`PART_GC16` ~468ms) 때문에 필기 레이턴시가 극심해 실사용이 어렵습니다.

**AOC RapidDraw**는 외부 필기 앱의 소스를 수정하지 않고도 다음 구조로 초저지연 필기감을 제공합니다:

1. **비터치 투명 오버레이 (`FLAG_NOT_TOUCHABLE | FLAG_NOT_FOCUSABLE`)**:
   - 외부 앱 위에 투명한 1px 오버레이를 띄우지만 터치/펜 입력은 가로채지 않고 **100% 아래쪽 외부 앱(OneNote 등)으로 통과**시킵니다.
2. **비독점 커널 EMR 동시 수신 (`libwetao3.so`)**:
   - 기기 내 `/system/lib64/libwetao3.so`를 런타임 JNI(`com.wetao.note.WetaoNoteNative`)로 호출해 `EVIOCGRAB` 없이 `/dev/input` Wacom 좌표를 비독점으로 동시에 읽고, `/dev/ebc` 하드웨어 OSD 오버레이에 **15~25ms급 임시 잉크**를 즉시 그립니다.
   - 제조사 바이너리는 앱에 포함하지 않으며, 기기 순정 펌웨어의 공개 라이브러리를 그대로 활용합니다.
3. **자동 소거 및 인계 (`native_clear`)**:
   - 필기가 멈춘 뒤 설정된 지연 시간(기본 `900ms`, 조절 가능)이 지나거나, 외부 앱에서 **스크롤이 감지(`TYPE_VIEW_SCROLLED`)**되면 OSD 임시 선만 즉시 비워, 그사이 뒤따라 렌더링된 외부 앱의 실제 잉크로 자연스럽게 이어집니다.

---

## 2. 🔐 루트 권한 및 순정 기기 호환성

- **루팅(Magisk) 불필요**:
  - 본 앱은 `su` 권한을 전혀 사용하지 않는 일반 사용자 앱입니다.
  - AOC 10W1D 순정 펌웨어의 `/system/etc/public.libraries.txt`에 `libwetao3.so`가 공개 라이브러리로 등록되어 있고, SELinux 정책 역시 일반 앱(`untrusted_app`)의 `/dev/ebc`·`/dev/input` 접근을 허용하고 있습니다.
- **타 기기 호환성**:
  - 동일한 `AOC_10W1D` / `YXZL01` (`wetao` 펌웨어) 순정 기기라면 루팅 없이 APK 설치만으로 바로 사용할 수 있습니다.
  - 단, 타 제조사 기기(삼성 갤럭시 탭, Onyx Boox, 크레마 등)에는 `libwetao3.so`가 없으므로 동작하지 않습니다.

---

## 3. 📲 설치 및 최초 권한 설정

### 3.1. APK 설치
- **PC ADB 설치**:
  ```powershell
  adb install -r AocRapidDraw-v0.2-mvp.apk
  ```
- 또는 태블릿 내 파일 관리자에서 APK를 직접 터치해 설치합니다.

### 3.2. 필수 권한 2가지 켜기 (기기 UI 또는 무루팅 ADB)
앱을 처음 실행하면 상단에 **[필수 권한 설정]** 카드가 나타납니다.

1. **다른 앱 위에 표시 (`SYSTEM_ALERT_WINDOW`)**:
   - 앱 내 **[1. 다른 앱 위에 표시 권한 허용]** 버튼 터치 후 허용.
2. **접근성 서비스 (`AOC RapidDraw 자동활성·스크롤감지`)**:
   - 앱 내 **[2. 접근성 서비스 켜기]** 버튼 터치 ➔ 목록에서 `AOC RapidDraw 자동활성·스크롤감지` 활성화.
   - *(만약 순정 커스텀 설정에서 접근성 화면 진입이 가리거나 불편한 경우, PC에서 무루팅 ADB로 즉시 활성화할 수 있습니다)*:
     ```powershell
     adb shell appops set io.github.zlkiki.aocrapiddraw SYSTEM_ALERT_WINDOW allow
     adb shell settings put secure accessibility_enabled 1
     adb shell settings put secure enabled_accessibility_services io.github.zlkiki.aocrapiddraw/io.github.zlkiki.aocrapiddraw.RapidDrawAccessibilityService
     ```

---

## 4. 🛠️ 사용 방법

### 4.1. 대상 외부 필기 앱 등록 및 자동 활성화
- 기본으로 **OneNote**(`com.microsoft.office.onenote`)가 등록되어 있습니다.
- **[+ 앱 추가]** 버튼을 눌러 설치된 다른 앱(Nebo, Saber, Xodo, Obsidian 등)을 추가할 수 있습니다.
- 접근성 서비스가 켜져 있으면 **대상 앱으로 전환 시 자동으로 OSD 어시스트가 켜지고**, 홈 화면 등 다른 앱으로 나가면 자동으로 대기 상태로 전환됩니다.

### 4.2. 앱별 필기 허용 구역 설정 (`[앱 열고 구역 설정]`)
상단 메뉴/툴바를 펜으로 터치할 때 임시 선이 그려지지 않도록, **앱별로 필기 허용 구역을 한 번만 맞춰 저장**해 둡니다.

1. 앱 목록 카드에서 **[앱 열고 구역 설정]**을 누릅니다. (또는 대상 앱 실행 중 상단 알림의 **`[구역설정]`** 클릭)
2. 대상 앱 화면 위에 반투명 영역 조절 가이드가 뜹니다.
3. 테두리 중앙의 **흰/검정 캡슐 손잡이를 직접 드래그**하거나 중앙 패널의 **상단/하단/좌/우 버튼**(`간격 10px / 20px / 50px` 배지 전환 가능)으로 툴바 바로 아래까지 영역을 맞춥니다.
4. **[저장 및 적용]**을 누르면 해당 앱 프로필로 영구 저장되어 다음부터 자동 적용됩니다.

### 4.3. 필기 · 소거 튜닝 옵션 (앱별 개별 저장)
- **OSD 임시 선 굵기**: `0.3` / `0.6` / `1.2` / `2.5` / `5.0` 프리셋 및 `-0.2` / `+0.2` 미세 조절.
- **펜 타입**: `볼펜(고정)` ↔ `필압 연동`.
- **소거 방식**:
  - `연속 유휴` *(기본)*: 필기가 멈춘 뒤 지정된 지연 시간(`500 / 700 / 900 / 1300 ms`)이 지나면 임시 선 일괄 소거.
  - `최대 2초 상한` / `최대 3초 상한`: 연속으로 오래 필기하더라도 첫 획 시작 후 해당 시간이 지나면 주기적으로 한 번씩 비워 잔상 누적 완화.
- **스크롤 즉시 소거**: `ON` 시 손가락 스크롤이 감지되면 지연 시간을 기다리지 않고 즉시 임시 선 소거.
- **화면 방향 (`회전`)**: `자동` (세로 `1`, 가로 `0`) 또는 수동 고정.

### 4.4. 상단 상주 알림 빠른 조작
대상 앱 사용 중 상단 알림창을 내리면 3가지 즉시 조작 버튼을 쓸 수 있습니다:
- **`[구역설정]`**: 현재 화면 위에 곧바로 구역 가이드 띄우기
- **`[즉시비우기]`**: OSD 임시 잉크 강제 소거
- **`[종료]`**: 서비스 완전 종료

---

## 5. ⚠️ 알려진 제약 (구조적 한계)

- **임시 선과 실제 선의 스타일 차이**: OSD 임시 선은 1비트 검정 선이므로, 외부 앱에서 형광펜·빨간펜·지우개를 골랐더라도 소거 직전까지는 검은 선으로 보입니다.
- **지우개 힌트**: 와콤 펜 사이드 버튼(`buttonState=32`)이나 지우개 펜촉(`toolType=4`) 입력 시 소거 지연을 최대 `300ms`로 단축합니다.
- **개별 획 단위 독립 소거 미지원**: `libwetao3.so`가 단일 OSD 비트맵을 사용하므로, 각 획을 개별적으로 시간차 소거하는 기능은 미지원입니다.

---

## 6. 🔧 PC에서 직접 빌드하기 (`build.py`)

Gradle 없이 JDK + Android SDK(`platforms/android-30`, `build-tools/34.0.0` 또는 `35.0.0`)만으로 즉시 빌드할 수 있습니다:

```powershell
python build.py
# 산출물: out/AocRapidDraw.apk
```

---

## 7. English Summary

**AOC RapidDraw (`io.github.zlkiki.aocrapiddraw`)** brings **no-root, low-latency (~15–25 ms) E-Ink handwriting** to third-party Android apps (such as OneNote, Saber, Xodo, Obsidian) on **AOC 10W1D (`YXZL01`)** and compatible Viwoods (`wetao`) Android 11 tablets.

- **No Root Required**: Calls the stock device's `/system/lib64/libwetao3.so` (whitelisted in `public.libraries.txt`) via non-exclusive Wacom EMR listener + `/dev/ebc` hardware OSD overlay. No vendor binary is bundled in this repo.
- **Pass-through Overlay**: Uses a non-touchable/non-focusable 1px overlay window so all pen/touch inputs pass directly to the underlying app while OSD ink appears immediately.
- **Per-App Profiles & Auto-Clear**: Automatically activates per target app via AccessibilityService, restricts rapid drawing to user-calibrated canvas bounds (excluding toolbars), supports thickness/pressure/rotation tuning, and clears temporary OSD ink on idle timeout or `TYPE_VIEW_SCROLLED`.
- **Build**: Run `python build.py` with JDK + Android SDK (`android-30`, `build-tools 34/35`), no Gradle required.
