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

## 시각 작업실 확장

- 가챠 등급에 1을 입력하면 1%로 고정하고 나머지4등급을 무작위로 배분하여 합계100% 유지. 0%,100% 및 소수 입력 지원. 변경 시 사용자 확률 사용을 자동 켬. 가챠 천장/10연차 최소보장은 별도 로직으로 남음.
- 화면 작업실: USB 검수 앱의 현재 화면을 PNG로 읽어 표시. 연속 영상 스트리밍이나 브라우저 내 전체 앱 재구현이 아님. 폰에서 화면을 이동한 뒤 새로고침. 검수 앱이 맨 앞에 없으면 캡처 거절. 토큰·Host 검사 유지, 다른 앱 캡처 없음.
- 도트 제작: 고양이/토끼/슬라임 로컬 자동 생성, 24×24 도트 브러시/지우개, 도감 추가, 기존 사용자 도트 불러오기·덮어쓰기. 외부 생성 API 없음. 정적1프레임, 기존 템플릿 움직임 사용.
- 이펙트: 기존 타격 효과의 색상·지속시간 편집. 웹 캔버스는 도식이며 새 스킬/피해 판정을 만들지 않음.
- 맵: 월드별 낮 하늘 상/하단 색상, 나무/수정/랜턴 배치·드래그·크기·삭제. X는 반복 맵 주기0~1, Y는 지면 위0~200dp. 실제 지형은 거래 데이터로 계산되어 편집 도식과 다를 수 있음. 소품은 최대100개, 테마10개.
- 몬스터: 전투 스프라이트 전체 크기0.25~4배. 정수 도트 배율로 반올림되므로 정확한 소수 배율과 시각 결과에 차이가 있음.
- 앱 소비 경로: VisualGameData / GameData / AnimalCatalog.sprite / MountainSceneView. USB 적용 후 앱의 revision/visualVersion 상태를 확인하며 확인 실패를 성공으로 표시하지 않음.
- 지원하지 않는 범위: 모든 UI 버튼 좌표/레이아웃 자유 편집, 애니메이션 프레임/스킬 로직/몬스터 AI/전체 지형 생성기, PNG 업로드, 모든 에셋의 제작 파이프라인. 이번 버전은 범위가 명시된 시각 편집기이며 범용 게임 엔진이 아님.

확률 자동 계산 검사(선택): `node tools/game-editor/test_math.js`. Node는 서버 실행에는 필요하지 않습니다.
