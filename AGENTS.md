# ssm20 개발 규칙

- 앱은 Android Java17/SDK36, 로컬 게임 에디터는 Python3.10+ 표준 라이브러리와 정적 HTML.
- 기존 가계부 거래·설정·게임 보유 데이터는 유지한다. 실사용 앱 설치는 adb install -r만 허용하며 서명 불일치 시 중단한다. uninstall, pm clear, 삭제 후 재설치로 우회하지 않는다.
- 파괴적 계측 테스트는 com.ssm.app.momentsqa에만 실행한다.
- 게임 설정 파일은 app/src/main/assets/game-data.json. 설정 필드를 추가할 때 Python/Java 검증과 소비 경로를 함께 연결한다.
- 로컬 에디터를 127.0.0.1 밖에 노출하지 않는다. 파일·ADB 작업의 호스트/토큰/Origin 검사와 패키지 허용목록을 유지한다.
- 기존 캐릭터 ID는 삭제 대신 신규 획득 중지. 새 캐릭터는 원본 템플릿 참조로 추가한다.
- 서명 키·거래DB·개인 백업·.local-game-editor는 커밋하지 않는다.
- 검증과 미검증을 구분해 기록한다. 알려진 전체 Lint/과거 계측 실패를 숨기거나 검사를 비활성화하지 않는다.
