# AOC 10W1D 비상 복구 매뉴얼

작업 중 기기 이상이나 부팅 장애가 발생했을 때 참조하는 복구 절차서입니다. 상위 절차부터 순서대로 진행하십시오.
모든 복구 절차는 사전 확보된 **기기 순정 백업(`aoc_backup` 디렉토리)**을 전제로 합니다. 타 기기의 덤프 파일(특히 `waveform.img`)은 절대 사용하지 마십시오.

| 구분 표기 | 정의 |
|:---:|:---|
| **[검증 완료]** | 본 기기(AOC 10W1D)에서 실측 및 복구 성공을 직접 확인한 절차 |
| **[미검증]** | 칩셋(RK3566) 구조상 유효하나 본 기기에서 직접 테스트하지 않은 절차 |

---

## 1. 증상별 조치 색인

| 증상 | 바로가기 |
|:---|:---|
| 임시 시스템(DSU) 부팅 후 로고에서 멈춤, PC ADB 미검출 | [2.1 DSU 부팅 중 멈춤](#21-dsu-부팅-중-멈춤) |
| 재부팅 후 PC `adb devices`에 기기 미검출 (기기는 정상 구동 중) | [2.2 PC에서 기기 미인식](#22-pc에서-기기-미인식) |
| 적용된 화면 복원 또는 비정상 출력 | [2.3 적용 화면 순정 복구](#23-적용-화면-순정-복구) |
| Magisk 루팅 후 Android 부팅은 되나 이상 동작 | [3. Android 부팅 가능 시: boot 원복 (fastboot)](#3-android-부팅-가능-시-boot-원복-fastboot) |
| **로고에서 계속 재부팅하고 PC가 아무것도 인식하지 못함** (ADB·fastboot 모두 없음) | [4.2 B. 상단 핀홀 진입](#42-loader--maskrom-모드-진입-경로) |
| **boot 변조 후 Android 부팅 불가 (블랙스크린 / 무한 루프)** | [4. Android 부팅 불가 시: MaskROM + RKDevTool 복구](#4-android-부팅-불가-시-maskrom--rkdevtool-복구) |

---

## 2. 일반 장애 조치

### 2.1. DSU 부팅 중 멈춤

- **조치**: 전원 버튼을 10초간 길게 눌러 전원을 완전 차단한 후 다시 켭니다. [검증 완료]
- DSU는 1회성 임시 부팅이므로 하드웨어 리셋 시 항상 순정 Android로 정상 부팅됩니다.

### 2.2. PC에서 기기 미인식

- **조치**: USB 케이블을 분리했다가 다시 연결합니다. [검증 완료]
- 이 기기는 재부팅 후 Windows 장치 관리자에는 표시되나 ADB 데몬과의 연결이 초기화되지 않는 현상이 빈번합니다. 케이블 재연결로 즉시 인식됩니다.

### 2.3. 적용 화면 순정 복구

- **조치**: **E-Ink 화면 바꾸기(`EinkScreens`)** 앱에서 각 화면의 **[순정으로]** 버튼을 누릅니다. [검증 완료]
  - 부팅 로고 및 충전 화면은 앱 최초 실행 시 자동 생성된 백업(`/sdcard/EinkScreens/backup/logo_original.img`)으로 원복됩니다.
  - 부팅 애니메이션은 모듈 비활성화 후 재부팅 시 순정으로 자동 환원됩니다.
- 앱 백업 파일이 유실된 경우, 사전 덤프한 `logo.img`를 기기에 전송 후 복원할 수 있습니다:
  ```powershell
  .\adb push aoc_backup\logo.img /sdcard/EinkScreens/backup/logo_original.img
  ```
- 참고: `logo` 파티션 데이터가 손상되어도 U-Boot 레벨에서 경고만 발생하고 시스템 부팅 자체는 계속 진행됩니다. 부팅 애니메이션 파일이 손상되면 Android 프레임워크가 AOSP 기본 애니메이션으로 자동 대체합니다.

---

## 3. Android 부팅 가능 시: boot 원복 (fastboot)

순정 `boot.img`를 fastbootd 모드에서 직접 플래시합니다. [검증 완료]

```powershell
.\adb reboot fastboot
.\fastboot devices                                   # fastboot 기기 확인
.\fastboot flash boot aoc_backup\boot.img
.\fastboot reboot
```

> [!WARNING]
> - `fastboot`는 `logo` 파티션을 인식하지 못합니다 (`Partition not found`). `logo`는 앱을 이용하거나 4장의 MaskROM 절차로 복구하십시오.
> - `fastboot flash` 외의 기타 파괴적 명령(`erase`, `format`, `-w`, `flashall`)은 사용하지 마십시오.

---

## 4. Android 부팅 불가 시: MaskROM + RKDevTool 복구

`boot` 파티션 손상으로 Android, `adb reboot fastboot`, DSU가 모두 불가능한 경우, Rockchip **Loader(Rockusb)** 또는 **MaskROM** 모드를 통해 PC에서 eMMC로 직접 이미지를 기록합니다. 대부분의 부트루프는 **분해 없이 상단 핀홀(4.2 B)**로 해결됩니다.

### 4.1. 준비 도구

| 구분 | 내용 |
|:---|:---|
| **DriverAssistant** | Rockchip USB 드라이버 (실측: v5.14). 설치 파일 실행 후 [드라이버 설치] 완료. |
| **RKDevTool** | Rockchip 공식 Windows 펌웨어 도구 (실측: v3.37). |
| **RK3566 로더 파일**(`.bin`) | Rockchip `rkbin` 공식 `rk356x_spl_loader_v1.16.112.bin` (RK3566/RK3568 공용). |
| **순정 백업 이미지** | `aoc_backup\boot.img`, 필요 시 `aoc_backup\logo.img`. |
| **USB 포트** | PC 본체 후면 USB 2.0 포트 사용 권장 (허브 및 전면 포트 지양). |

### 4.2. Loader / MaskROM 모드 진입 경로

| 경로 | 필요 조건 | 상태 |
|:---|:---|:---:|
| **A. 소프트웨어 진입**<br>`adb reboot loader` ➔ RKDevTool `Found One LOADER Device` ➔ *(필요 시)* **[Go Maskrom]** 클릭 | Android·ADB 동작 중 | **[검증 완료]** |
| **B. 상단 핀홀 + USB 연결 (부트루프 시 1순위, 분해 불필요)**<br>아래 절차 참조 ➔ `Found One LOADER Device` | U-Boot 정상 (`boot`만 손상되어 로고에서 재부팅하는 경우 포함) | **[검증 완료]** |
| **C. 전원 버튼을 누른 채 USB 연결**<br>USB 분리 ➔ 전원 10초(완전 종료) ➔ 전원 버튼을 누른 채 USB 연결 ➔ `Found One MASKROM Device` | **U-Boot(`uboot` 파티션)가 손상된 경우에만** 동작 (SPL이 MaskROM으로 넘어감). U-Boot가 정상이면 동작하지 않음 | **[검증 완료 — U-Boot 손상 상태]** |
| **D. 기판 eMMC CLK/D0 테스트포인트 접지** | B·C가 모두 실패할 때 최후 수단 (후면 분해 필요) | [미검증] |

#### B. 상단 핀홀 진입 절차

상단면 **전원 버튼 바로 옆의 작은 구멍(핀홀)**은 리셋 버튼이 아니라 U-Boot가 다운로드 키로 쓰는 **VOL+ 스위치**(`SARADC0 volumeup-key`)입니다.

![상단면: 파란 상자 = 전원 버튼, 빨간 원 = 핀홀](./images/12_pinhole_top_edge.jpg)

1. USB 케이블을 뽑습니다.
2. 전원 버튼을 **10~15초** 눌러 기기를 완전히 끕니다 (재부팅 반복이 멈출 때까지).
3. 유심 핀처럼 끝이 뭉툭한 핀으로 핀홀을 **누른 채 유지**합니다.
4. 누른 상태로 PC와 USB-C 케이블을 연결합니다.
5. RKDevTool 아래쪽에 **`Found One LOADER Device`**가 표시되면 핀을 뗍니다. 이후 [4.3](#43-boot-복구-절차-download-image-탭) 절차로 boot를 기록합니다.

> [!NOTE]
> **동작 원리 (Rockchip U-Boot `setup_download_mode`)**: 부팅 시 VOL+ 키가 눌려 있고 USB 전원(VBUS)이 들어오면 Rockusb(Loader) 모드로 들어갑니다. 그래서 핀홀을 누른 **상태로 USB를 연결**해야 합니다. 키만 누르고 USB가 없으면 U-Boot는 recovery 모드로 가도록 되어 있습니다 [미검증].

- 기기 정상 연결 시 RKDevTool 하단 상태 표시에 `Found One LOADER Device` 또는 `Found One MASKROM Device`가 출력됩니다. (장치 관리자: Rockchip VID `2207`, PID `350A`).

### 4.3. boot 복구 절차 (Download Image 탭)

빈 `backup` 파티션 영역에 테스트 데이터를 지정 주소로 정확히 쓰고, 타 영역에 영향이 없음을 사전 실측 검증하였습니다. 또한 `Found One LOADER Device` 상태에서도 `Boot` 행 단독 쓰기(`Write by Address`) 후 `ResetDevice`로 정상 복구됨을 실측 확인했습니다. [검증 완료]

```text
┌ RKDevTool ─ [Download Image] [Upgrade Firmware] [Advanced Function] ─────────────┐
│  #   ☑   주소(Address)     이름(Name)   경로(Path)                                 │
│  1   ☑   0x00000000        Loader       ...\rk356x_spl_loader_*.bin   ← ① 체크    │
│  2   ☐   0x00009000        Misc                                       ← 체크 해제 │
│  3   ☑   0x0000D800        Boot         ...\aoc_backup\boot.img       ← ② 체크    │
│  4   ☐   0x0002F800        Recovery                                   ← 체크 해제 │
│  …   ☐   (나머지 전부)                                                ← 체크 해제 │
│                                                                                   │
│  ☑ Write by Address   ← ③ 필수 체크                      [ Run ]  ← ④             │
│  Found One MASKROM Device                                                         │
└───────────────────────────────────────────────────────────────────────────────────┘
```

1. **Download Image** 탭에서:
   - **`Found One LOADER Device` 상태**: **Loader 행은 체크 해제(`☐`)**하고 **Boot 행(`0x0000D800`)만 체크(`☑`)**합니다. (SPL 영역 불필요 덮어쓰기 방지)
   - **`Found One MASKROM Device` 상태**: **Loader 행(`0x00000000`)과 Boot 행(`0x0000D800`) 두 개만 체크(`☑`)**합니다.
   - 나머지 모든 행은 **체크를 해제**합니다.
2. Loader 경로 칸(MASKROM 시)에 로더 `.bin` 파일을, Boot 경로 칸에 `aoc_backup\boot.img`를 지정합니다.
3. Boot 행 주소가 **`0x0000D800`**인지 확인합니다 (eMMC 절대 섹터 LBA).
4. **Write by Address** 항목을 체크한 후 **[ Run ]** 버튼을 클릭합니다.
5. 로그 창에 `Download boot... (100%)` ➔ `Download image OK`가 출력되면 완료입니다. (자동 재부팅되지 않고 `LOADER` 상태에 머무르면 **Advanced Function** 탭 ➔ **[ResetDevice]** 클릭 또는 케이블 분리 후 전원 10초 종료 후 재부팅)

`logo` 파티션을 복구할 경우 동일한 방식으로 **주소 `0x007FB800`**에 `aoc_backup\logo.img`를 지정하여 기록합니다.

### 4.4. 금지 사항

> [!CAUTION]
> - **Upgrade Firmware** 탭의 기능, **Erase Flash**, **EraseAll** 버튼은 eMMC 전체 영역을 포맷하므로 절대 클릭하지 마십시오.
> - `waveform`(주소 `0x00008000`)은 패널 고유 보정값이므로 기록하지 마십시오.
> - 주소가 불분명한 파티션에 임의로 기록하지 마십시오. 파티션 주소는 [DSU 덤프 가이드 §12](./DSU_DUMP_GUIDE.md#12-기기-정보-파티션-표-등)의 파티션 표를 준수해야 합니다.

### 4.5. 기술 참고 사항 (실측 기반)

- RKDevTool의 주소 단위는 **eMMC 절대 섹터(512바이트 LBA)**입니다. 기본 행 주소(Misc `0x9000`, Boot `0xD800`, Recovery `0x2F800`)는 GPT 파티션 시작 섹터와 1:1로 일치합니다.
- MaskROM 모드에서의 **쓰기(Write)** 동작에는 32MB LBA 제한이 없습니다. 읽기(`ExportImage`) 시에만 32MB 초과 구간이 `0xCC`로 채워집니다.
- RKDevTool 실행 시 `Download IDB`가 자동 수행되나, 동일 로더 사용 시 GPT 및 IDB 영역 바이너리는 변형되지 않습니다 (해시 일치 확인).
- 명령줄 `rkdeveloptool`(libusb)은 Windows의 `rockusb.sys` 드라이버와 통신 충돌이 발생하므로 RKDevTool GUI를 사용해야 합니다.

---

### 4.6. boot 이미지를 직접 고칠 때 주의 (부트루프 사례 및 사전 검증)

Magisk 패치처럼 검증된 도구가 아니라 boot 이미지 안의 커널 DTB 값을 직접 바꾸면, 로고에서 무한 재부팅하고 PC에서 아무 장치도 인식되지 않는 상태가 될 수 있습니다. 이 기기에서 실제로 발생했고, 4.2 B(상단 핀홀) + 4.3 절차로 복구했습니다 [검증 완료].

- 이 기기의 boot 이미지는 커널 DTB를 두 곳에 갖고 있습니다: 헤더 v2의 `dtb` 영역, 그리고 `second` 영역의 Rockchip 리소스(`RSCE`) 안 `rk-kernel.dtb`.
- 리소스 항목(`tag[4] name[220] hash[32] hash_size blk_offset size`)에는 **`rk-kernel.dtb`의 SHA1**(`hash_size=20`)이 들어 있고, U-Boot가 부팅할 때 검사합니다 (불일치 시 `Invalid DTB hash !`). 헤더의 `id`(SHA1)도 별도로 검사합니다.
- **확정 원인 (실측 검증 완료)**: 11-27 부트루프를 일으킨 패치 이미지와 원본 이미지를 바이너리 대조한 결과, 두 DTB 값과 boot 헤더 `id`만 갱신하고 **`RSCE` 리소스 항목의 `rk-kernel.dtb` SHA1(오프셋 224~243)을 그대로 두어** U-Boot가 커널 DTB 로드를 거부하고 부트루프가 발생했음이 확인되었습니다.
- **위험도를 낮추는 필수 안전 절차**:
  1. 작업 전 반드시 **원본 `boot.img` 백업**을 PC에 두고, 4.2 B(상단 핀홀) 진입이 되는지 확인합니다.
  2. DTB를 수정했다면 `RSCE` 내 `rk-kernel.dtb`와 헤더 v2 `dtb`를 동일하게 맞춘 뒤, **`RSCE` 항목 SHA1을 먼저 갱신하고 `boot` 헤더 `id`(SHA1)를 마지막에 재계산**합니다.
  3. 기기에 쓰기 전에 반드시 검증 도구로 무결성 검사를 통과(`합격`)하는지 확인하십시오:
     ```powershell
     python tools\bootimg_check.py verify patched_boot.img
     ```
     *(boot 헤더 `id`, `RSCE` 10개 엔트리 해시, FDT 매직 `0xd00dfeed`, 두 DTB 바이트 일치 여부를 모두 검사하여 해시 누락 이미지를 플래싱 전에 차단합니다.)*

---

## English Summary

Recovery procedure hierarchy:

1. **DSU Stalled**: Hold power button for 10 seconds to force shutdown. Device boots back into stock OS upon power-on. [Verified]
2. **ADB Missing After Reboot**: Replug USB cable. [Verified]
3. **Screen Rollback**: Use [Stock] button inside the EinkScreens app, or push stock `logo.img` to `/sdcard/EinkScreens/backup/logo_original.img`.
4. **Android Bootable**: Run `adb reboot fastboot` → `fastboot flash boot aoc_backup\boot.img`. [Verified]
5. **Boot loop, PC detects nothing**: Unplug USB → hold power 10–15 s → press and hold the **pinhole next to the power button** (it is the VOL+ / download key, not a reset) → plug USB in → RKDevTool shows `Found One LOADER Device`. Then write only the **Boot** row (see 6). [Verified]
6. **Android Unbootable**: Enter Loader mode (pinhole, above) or MaskROM mode (holding the power button works only when U-Boot itself is damaged), open RKDevTool **Download Image** tab, check only **Boot** in Loader mode, or Loader (`rk356x_spl_loader_*.bin`) + Boot in MaskROM mode, set Boot (`aoc_backup\boot.img` at LBA `0x0000D800`), check **Write by Address**, and execute **Run**. Logo recovery is at LBA `0x007FB800`. [Verified]
7. **Hand-editing boot.img**: the RSCE resource entry for `rk-kernel.dtb` carries its own SHA1 that U-Boot verifies (`Invalid DTB hash !`), in addition to the header `id`. Binary inspection of our 2026-11-27 boot-loop image confirmed that updating both DTBs and the header `id` while leaving the RSCE `rk-kernel.dtb` SHA1 stale causes the boot loop. Before flashing any custom `boot.img`, always run `python tools/bootimg_check.py verify <image>` to verify both header `id` and all RSCE entry hashes.
