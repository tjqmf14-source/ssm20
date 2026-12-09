# 지출냥이 로컬 데이터 에디터

Windows / macOS, Python 3.10 이상. pip 패키지나 Node 설치가 필요하지 않습니다.

## 회사 컴퓨터에서 시작

```sh
git clone https://github.com/tjqmf14-source/ssm20.git
cd ssm20
python3 tools/game-editor/server.py
```

Windows에서는 `tools/game-editor/start.cmd` 더블클릭 또는 `python tools/game-editor/server.py`.
Mac에서는 `sh tools/game-editor/start.sh`.
브라우저에서 http://127.0.0.1:8765 를 엽니다. 포트 충돌 시 `--port 8766`을 사용합니다.

## 편집과 적용

- 경제·전투: 가챠 가격·천장, 적 HP/공격, 코인 보상, 방치 상한, 수면 시간.
- 성장: 별 강화 비용5개, 능력 배율6개.
- 확률: 일반/레어/에픽/유니크/신화. 합계100% 검사. 직접 설정 사용을 켜야 적용. 끄면 기존 소환 레벨별 확률 사용.
- 탭: 하단6개 메뉴의 순서, 스와이프 순서와 함께 변경. 임의 화면 캔버스/개별 버튼 좌표 편집은 지원하지 않음.
- 캐릭터205종: 이름·월드 변경, 획득 중지, 원본 도트 템플릿 복제 추가. 임의 새 이미지·새 스킬·완전 삭제는 지원하지 않음. 기존 ID는 보유 데이터 보호를 위해 유지. 획득 중지는 기존 보유 동물 제거가 아님.
- 상점: 기본 장비/캠핑 상품31개의 가격. 무기·스킨·모든 시설 가격은 아직 이 에디터에 연결되지 않음.
- JSON 저장: `app/src/main/assets/game-data.json`에 원자적 저장. 이전 파일은 `.local-game-editor/history/`에 보관하며 Git에서 제외.
- USB 폰에 적용: 먼저 저장한 뒤 앱 전용 파일에 전달하고 앱을 다시 엶. APK 설치·제거·거래DB 변경·외부 업로드 없음.
- 기본 대상은 검수 앱. 실제 앱 선택은 서명 호환 디버그 앱에 설정 로더가 설치되어 있어야 함.

## 휴대폰 최초 준비

JDK17, Android SDK36, USB 디버깅이 승인된 휴대폰 한 대. `ANDROID_HOME` 또는 `ANDROID_SDK_ROOT`로 SDK 경로 지정, 또는 adb를 PATH에 등록합니다.

```sh
./gradlew -PssmApplicationId=com.ssm.app.momentsqa assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Windows는 `gradlew.bat` 사용. PowerShell에서는 속성을 `'-PssmApplicationId=com.ssm.app.momentsqa'`처럼 따옴표로 묶습니다.
검수앱이 설치되면 에디터에서 검수 앱 대상으로 적용합니다.
실사용 앱 업데이트도 반드시 `adb install -r`로 진행합니다. 서명 불일치 시 중단하며 삭제·재설치하지 않습니다. 이 PC의 키와 기존 개인 앱의 키가 달라 본 앱 업데이트는 현재 차단된 상태입니다.

설정 로더는 기본 JSON을 모든 빌드에서 읽고, USB 덮어쓰기 파일은 디버그 앱에서만 읽습니다. 잘못된 외부 JSON은 기본 JSON으로 복귀합니다. 실시간 무중단 핫리로드가 아니라 재시작 적용입니다. 입력 중인 거래를 먼저 저장한 뒤 적용하세요.

## Git으로 회사/집 이어가기

```sh
git pull --ff-only
# 편집 후 JSON 저장
git add app/src/main/assets/game-data.json
git commit -m "Tune game settings"
git push
```

에디터의 폰 적용 버튼은 Git에 자동 커밋하지 않습니다. 저장 파일은 로컬 repo에 반영됩니다. UI를 새로 열면 현재 저장 파일을 읽습니다. 동시 편집은 피하세요.
복원 탭에서 이전 저장본을 새 revision으로 저장하고 다시 폰에 적용합니다. 새 PC에서는 로컬 복구 기록 대신 Git 이력을 사용합니다.

## 검사

```sh
python3 -m unittest discover -s tools/game-editor -p test_editor.py
./gradlew testDebugUnitTest assembleDebug
./gradlew -PssmApplicationId=com.ssm.app.momentsqa -Pandroid.testInstrumentationRunnerArguments.class=com.ssm.app.GameDataInstrumentedTest connectedDebugAndroidTest
```

기존 전체 lint/전체 계측의 알려진 실패는 `docs/implementation/` 검증 기록을 확인하세요. 이 에디터의 표적 통과가 전체 QA 통과를 의미하지 않습니다.
