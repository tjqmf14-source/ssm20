# 몬스터·이펙트·환경 제작실 확장

요청 범위는 앱 제작 기능의 지속 확장이다. 이번 변경은 새 몬스터의 실제 전투 출현, 물리 타격 패턴, 월드 환경에 집중했다. 앱 전체의 모든 기능을 범용 에디터로 바꾼 완료판은 아니다.

## 구현

- `visual.monsters[]`: 기존 잡몹 템플릿을 참조하는 랜덤 색상 변종. 최대60종, 고유 ID, 이름, 출현 월드, 활성 상태, 출현 가중치, HP·공격력·속도 배율, 크기, 색상. 삭제 대신 출현 중지. 원본 도트 윤곽·투명도와4프레임 모션을 유지한다. 앱의 실제 생성 함수가 가중치 추첨을 하고 실제 전투 능력치·렌더러가 새 설정을 소비한다. 중간보스·보스 구간에는 삽입하지 않는다.
- `visual.effect`: 기존 색상·수명 외에 native/ring/burst/cross 패턴과 크기·입자 수. 실제 물리 타격 풀에서 렌더링한다. 새 스킬 로직이나 데미지는 만들지 않는다.
- `visual.themes[]`: 월드별 비·눈·불씨, 밀도·속도, 잔디·흙·물 색상. 실제 지형 색상 계산과 날씨 렌더링에 연결했다. 낮 하늘 색상과 기존 소품 배치도 함께 사용한다.
- 제작실별 실제 QA 화면 가져오기와 저장 전 적용 미리보기. Host/Origin/토큰 및 패키지 제한을 유지한다. 새 필드에는 `workshopVersion:1` 적용 확인이 필요하다.
- Python/Java에서 각 필드·개수·배율·템플릿을 검증한다. 원래 설정에 새 필드가 없으면 기존 동작을 유지한다. 새 런타임 의존성 없음.
- 회복 회귀 검사의 고정10초 기대값을 현재 설정에서 읽도록 수정했다. 사용자의5초 회복 설정을 바꾸거나 테스트를 비활성화하지 않았다.

## 검증 근거

- Python `test_editor.py`:21 tests, PASS. 생성 몬스터의 잘못된 템플릿·중복·최대 개수·능력치·효과·환경 경계와 구형 APK의 적용 확인 거절을 포함한다.
- Node 확률 검사: 기본35개와 확률 고정 검사 PASS. `content-workshop.js` syntax PASS.
- `testDebugUnitTest`:97 tests, failures0, errors0.
- `assembleDebug`, `assembleRelease`: PASS.
- `lintDebug`: FAIL. 알려진34개 오류가 남아 있다. 새 WorkshopData/WorkshopRenderer/ContentWorkshop 파일을 지목한 Lint 항목은0개다. 검사 비활성화나 baseline 추가는 하지 않았다.
- Galaxy S25+ SM-S936N Android17, USB serial R3CXC0M34RR: QA 및 테스트 APK를 모두 `adb install -r`로 설치했다.
- 직접 `am instrument -w -e class ...` 실행: `ContentWorkshopInstrumentedTest`4개, `NativeWorkshopInstrumentedTest`2개, `GameDataInstrumentedTest`2개, `BalancePatchInstrumentedTest`2개, **OK (10 tests)**. 최초 회귀 실행은 회복 시간 고정값 때문에1개 실패했고, 설정 기반 검사로 수정 후10개 모두 재실행했다.
- 새 계측은 월드별 가중치 통계, 출현 중지, 실제 적 생성 함수의 HP·공격력·속도 반영, 중간보스·보스 보존,4프레임 변종 투명도,3개 타격 패턴·3개 날씨의 실제 Bitmap 픽셀, 지형 색상 조회, 잘못된 데이터 거부를 검사한다.
- 브라우저에서 생성 몬스터 이름·원본·월드·HP·가중치 편집→목록 추가와 자동50% 비중 표시를 확인했다. 링 효과·눈 환경 편집을 확인했다. 실제 QA에 비 환경을 저장 전 미리보기로 전달하고 적용 확인 및1440px 원본 화면 로드를 확인했다.304px 브라우저 폭에서 가로 overflow 없음. 테스트용 몬스터와 환경은 저장하지 않았고 QA에는 원래 환경을 다시 적용했다.

## 설치·보존·한계

- 실사용 `com.ssm.app`의 설치 APK를 새로 읽어 SHA256 서명을 확인했다. 설치본 `d50c8fac229a826e56fa8bb3c2f416062e8e24e26e0abf3521d2bdc0dcef2130`, 로컬 후보 `50fe806bb0bdd02272f4a05959b67c6ce070a39f9c2009bb9bcc4d9215f6810e`. 불일치하므로 실사용 APK 설치를 중단했다. uninstall/pm clear/데이터 복원 우회는 하지 않았다. 새 기능은 QA 패키지에 설치되어 있다. 같은 서명 키로 빌드해야 실사용 앱에 안전하게 덮어쓸 수 있다.
- 기존 사용자 변경 `game-data.json` revision9 및 보스 크기 설정과 `.qa/codex-completion-20261209/`는 보존하고 이번 기능 커밋에는 포함하지 않는다. 개인 APK·로그·화면은 `.local-game-editor/` 안에만 보관하며 커밋하지 않는다.
- 새 몬스터는 원본 템플릿 색상 변종이다. 새로운 골격·프레임을 생성하는 외부 AI 모델, 퀘스트/보스 스킬 스크립트 편집, 임의 새 네이티브 버튼·행동 생성, 지형 충돌/길찾기 편집, 앱 전체의 독립 웹 복제는 NOT IMPLEMENTED.
- 전체 과거 계측 모음은 NOT RUN. 이번 관련10개만 실행했다. 실제 실사용 앱에서 새 기능 실행은 서명 불일치로 NOT RUN. 검수 화면은 수동 갱신 PNG이며 라이브 스트리밍이 아니다.
- REA `list_adb_devices`는 서버의 기본 adb 경로가 없어 capability_unavailable로 실패했다. 재시작·설치 없이 기존 Android SDK의 ADB 절대 경로로 기기 확인·검사를 진행했다.
- 복구: 기능 커밋 revert, 설정은 기존 로컬 저장 이력 또는 Git 버전으로 복원 후 별도 적용. 개인 거래 데이터를 변경하는 마이그레이션 없음.
