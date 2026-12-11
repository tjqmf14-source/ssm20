# 거지 키우기 실제 앱 작업실

Python3.10+ 표준 라이브러리. 서버 실행에 pip/Node 패키지는 필요 없습니다.

## 시작

```sh
git clone https://github.com/tjqmf14-source/ssm20.git
cd ssm20
python3 tools/game-editor/server.py
```

Windows: `tools/game-editor/start.cmd` 또는 `python tools/game-editor/server.py`.
Mac: `sh tools/game-editor/start.sh`.
브라우저: http://127.0.0.1:8765 . 포트 충돌은 `--port 8766`.
회사 PC에서 이미 클론했다면 먼저 `git pull --ff-only`.

## 확률 고정

각 등급의 고정 버튼은 다른 등급을 수정할 때 해당 값을 유지합니다. 고정한 행 자체에는 직접 새 값을 입력할 수 있습니다. 전설·신화는 기본 고정입니다.

- 예: 전설1% 입력 → 고정 유지 → 일반/레어를 바꿔도 전설1% 유지.
- 여러 등급 동시 고정. 미고정 나머지에만 무작위 배분하여 합계100% 유지.
- 고정 합계100% 초과 또는 배분할 행이 없으면 변경 거절.
- 고정하면 직접 확률 사용을 함께 켭니다. 자동 소환 레벨별 상승을 사용하려면 모든 고정을 해제해야 합니다.
- 고정은 기본 확률입니다. 천장/10연차 보장에 따른 최종 획득률은 별도입니다.

## 실제 화면 선택·편집

1. USB 폰에서 최신 **검수 앱**을 열고 대화상자를 닫습니다.
2. 화면 작업실 → 실제 화면 불러오기.
3. 실제 이미지 위에서 선택/드래그하거나 실제 뷰 목록에서 선택.
4. 위치·크기·문구·글자색을 편집.
5. 검수 앱에서 실제로 미리보기 → 같은 페이지를 다시 렌더링하여 결과 확인.
6. 최종 JSON 저장/USB 적용으로 파일에 반영.

현재 앱 메인6개 페이지의 기존 네이티브 뷰 translation/scale/text 설정을 편집합니다. 입력칸과 실제 거래값은 제외합니다. 새 버튼 생성/클릭 코드, 대화상자 전체 편집, Canvas 내부 모든 게임 엔티티의 자유 편집은 아직 지원하지 않습니다. 화면 구조가 바뀌어 경로·종류·원문이 다르면 오래된 설정은 적용하지 않습니다.

실제 화면 편집은 USB Android 런타임이 필요합니다. 앱을 브라우저에 독립 실행하도록 전체 포팅한 것은 아닙니다. 다른 앱이 맨 앞이면 캡처하지 않습니다. 마지막 이미지 위 드래그는 초안 표시이며 미리보기 버튼을 눌러 실제 앱 결과를 갱신합니다.

## 앱 스타일 랜덤 캐릭터

직접 도트를 찍는 방식 대신 앱이 렌더링한 원본205종과 무늬/파츠를 변형한128개 원형을 사용합니다.

- 앱 전체에서 랜덤 또는 특정 원본 선택 → 앱 스타일로 랜덤 생성.
- 윤곽·비율·팔레트 처리는 앱 렌더러 기준. 원형 선택과 팔레트 변주를 무작위 조합.
- 이름 입력 → 생성 캐릭터 도감 추가 → JSON 저장/USB 적용.
-8~96px,2~16색 보존. 정적1프레임이며 움직임/전투는 기존 템플릿 모션 사용.
- 외부 유료/AI API 없음. 새로운 해부학과 애니메이션을 무제한으로 그리는 AI 생성 기능은 아닙니다.

## 실제 몬스터

실제 이름/이미지/월드/ID로 잡몹30·중간보스10·보스10을 표시합니다. 선택한 몬스터의 크기만 수정합니다. 레이드/특수 이벤트 몬스터는 별도 확장 대상입니다. 앱은 정수 도트 배율로 반올림합니다.

`tools/game-editor/assets/`는 게임 아트만 포함합니다. 회사 PC에서도 폰 없이 캐릭터 생성/몬스터 목록을 열 수 있습니다. 원본 갱신은 최신 검수 앱 실행 후 앱 원본 도트 동기화. 개인 화면·뷰 트리·거래DB·키는 이 묶음에 들어가지 않습니다.

## 다른 편집

- 경제·전투: 가챠 가격/천장, 적 HP/공격, 코인 보상, 방치 상한, 수면 시간.
- 성급: 조각 비용5개·능력 배율6개.
- 맵: 낮 하늘2색, 나무/수정/랜턴100개까지 배치·드래그·크기·삭제. 웹 도식과 실제 거래 지형은 다를 수 있습니다.
- 이펙트: 기존 타격 색상·수명. 새 피해 판정/스킬 로직은 만들지 않습니다.
- 상점: 기본 장비/캠핑31개 가격. 모든 무기/스킨/시설은 아직 연결되지 않았습니다.
- JSON 가져오기/내보내기, 이전 저장본 복원, 하단 탭 순서.

## 폰 최초 준비

JDK17, Android SDK36, USB 디버깅이 승인된 폰 한 대. SDK를 ANDROID_HOME/ANDROID_SDK_ROOT 또는 adb PATH로 연결.

```sh
./gradlew -PssmApplicationId=com.ssm.app.momentsqa assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Windows는 `gradlew.bat`. PowerShell은 속성을 `'-PssmApplicationId=com.ssm.app.momentsqa'`처럼 묶습니다.

실사용 앱은 반드시 **adb install -r**. 서명 불일치 시 중단하며 삭제로 우회하지 않습니다. 이 PC의 키와 기존 개인 앱의 서명 불일치가 확인되어 실제 개인 앱 업데이트는 미완료입니다.

JSON 로더는 기본 assets를 읽고 USB 덮어쓰기는 디버그 앱에서만 허용합니다. 잘못된 외부 JSON은 기본 assets로 복귀합니다. 화면 편집 미리보기는 QA 전용 reload로 현재 페이지 갱신. 일반 USB 적용은 저장 후 앱을 다시 엽니다. 입력 중인 거래를 먼저 저장하세요.

## 저장·회사/집 이어가기·복구

저장 파일: `app/src/main/assets/game-data.json`.
이전 파일: `.local-game-editor/history/`(Git 제외). 원자적 저장, 복원도 새 revision.

```sh
git pull --ff-only
# 에디터에서 JSON 저장
git add app/src/main/assets/game-data.json
git commit -m "Tune game settings"
git push
```

현재 집 작업폴더의 브랜치가 `codex/local-game-editor`라면 회사의 main에 전달할 때 `git push ssm20 HEAD:main`을 사용합니다. 회사에서 새로 clone한 main에서는 위 `git push`를 사용합니다.

자동 Git 커밋은 하지 않습니다. 새 PC는 로컬 이력 대신 Git 이력으로 복구합니다. 동시에 같은 설정을 편집하지 마세요. 미리보기는 검수 앱 파일에만 임시 반영되며 최종 JSON 저장은 별도입니다.

## 검증

적용 대상의 기본값은 **내 거지 키우기 · 실사용 앱** (`com.ssm.app`)입니다. 수정 후 상단 **USB 폰에 적용** 또는 제작실의 **선택한 앱에 저장·적용**을 누르면 JSON 저장과 USB 전달, 앱 재시작, 적용 응답 확인까지 진행합니다. 설정을 저장하는 것만으로는 폰에 전달하지 않습니다. 검수 앱이 필요한 경우 상단에서 명시적으로 선택합니다. 적용 중에는 대상 선택을 잠가 다른 패키지로 바뀌지 않도록 합니다. 이 경로는 APK 설치나 데이터 초기화를 실행하지 않습니다.

실제 화면 캡처·뷰 목록 내보내기와 재시작 없는 임시 미리보기는 계속 검수 앱 전용입니다. **선택한 앱에 저장·적용**과 **검수 앱에 현재 설정 미리보기**를 구분하세요.

### 몬스터·이펙트·환경 제작실

- **몬스터 생성 · 출현**: 앱의 실제 잡몹30종을 바탕으로 색상 변종을 랜덤 생성합니다. 새 몬스터의 이름·월드·체력·공격력·이동속도·크기·출현 가중치를 편집하고 출현 목록에 추가합니다. ID를 삭제하지 않고 출현 중지로 보존합니다. 최대60종이며 기존 4프레임 애니메이션을 재사용합니다. 새로운 골격을 그리는 외부 AI 생성기는 아닙니다.
- 출현은 해당 월드의 다음 **일반 잡몹** 생성부터 반영됩니다. 기본 잡몹 전체 가중치는3, 생성 몬스터의 기본 가중치는1이므로 하나만 추가하면25%입니다. UI의 비중은 해당 월드의 활성 몬스터 가중치를 합산해 자동 계산합니다. 중간보스·보스·레이드 출현은 바꾸지 않습니다. 능력치 배율은 선택 원본의 기본 배율과 해당 출현 월드의 레벨링에 곱합니다.
- **타격 이펙트**: 원래 종별 타격 또는 픽셀 링·입자 폭발·교차 베기를 선택하고 색상·지속시간·크기·입자 수를 편집합니다. 물리 타격 시각 효과에 적용되며 피해 판정과 필살기 스킬 코드는 별도입니다.
- **환경 개발실**: 월드별 낮 하늘·지면·흙·물 색상, 비·눈·불씨, 밀도·속도를 편집합니다. 지면 색상은 기존 시간대 조명을 유지합니다. 기존 **맵 배치 · 테마**에서 나무·수정·랜턴을 배치합니다. 거래 데이터로 만들어지는 지형 형상은 편집하지 않습니다.
- 제작실의 웹 캔버스는 도식입니다. 각 제작실의 **검수 앱의 실제 화면**에서 실제 폰 렌더링을 가져올 수 있습니다. **검수 앱에 현재 설정 미리보기**는 저장 전 JSON을 검수 앱에 전달하고 실제 화면을 갱신합니다. 앱에서 해당 월드를 직접 열어야 하며, 실시간 영상 스트리밍은 아닙니다.
- 최종 반영은 기존과 같이 **JSON 저장 → USB 폰에 적용**입니다. 생성 몬스터·새 패턴·환경 설정은 새 APK가 필요합니다. 서버가 `workshopVersion:1` 적용 응답을 검사하여 이전 APK가 새 필드를 무시한 경우 성공으로 표시하지 않습니다.
- 실제 계정의 가계부 거래·보유 데이터는 편집 대상이 아닙니다. 검수 앱과 실사용 앱을 구분하고 설치 시 `adb install -r`를 유지합니다.

확장 필드는 `visual.monsters[]`, `visual.effect.{pattern,size,particles}`, `visual.themes[].{grass,earth,water,weather,weatherAmount,weatherSpeed}`입니다. 새 필드는 선택 사항이어서 기존 JSON도 그대로 읽습니다. Python과 Android 검증이 함께 적용됩니다. 새 런타임 의존성은 없습니다.

```sh
python3 -m unittest discover -s tools/game-editor -p test_editor.py
node tools/game-editor/test_math.js
./gradlew testDebugUnitTest assembleDebug
./gradlew -PssmApplicationId=com.ssm.app.momentsqa -Pandroid.testInstrumentationRunnerArguments.class=com.ssm.app.NativeWorkshopInstrumentedTest connectedDebugAndroidTest
./gradlew -PssmApplicationId=com.ssm.app.momentsqa -Pandroid.testInstrumentationRunnerArguments.class=com.ssm.app.ContentWorkshopInstrumentedTest connectedDebugAndroidTest
```

Node는 검사에만 선택 사용. 전체 Lint/기존 전체 계측의 알려진 실패는 `docs/implementation/` 보고 참고. 새 표적 검증 통과가 전체 앱 검수 통과를 의미하지 않습니다.
