# 폭탄 해체 협동 게임 (COOP DEFUSE)

네트워크프로그래밍 기말 텀프로젝트. Java, java.net 소켓(TCP), Swing, 멀티스레드.
서버 1개와 클라이언트 2개(해체반, 전문가)가 서버를 거쳐 메시지를 주고받는 2인 협동 게임이다.

## 폴더 구조
```
src/
├─ common/   서버·클라이언트가 같이 쓰는 것 (Protocol, Constants, Role, Room, WireColor, GamePhase, MapData)
├─ server/   서버
└─ client/   클라이언트 (UiStyle 포함)
res/images/  게임 이미지 (파일 목록은 res/images/README.md)
res/fonts/   글꼴 파일 (res/fonts/README.md)
docs/PROTOCOL.md    메시지 규격 표
docs/UI_LAYOUT.md   화면 크기, 색, 글꼴 (피그마 기준)
test/ProtocolCheck.java   Protocol 점검 프로그램
```

## 파일별 담당
모든 .java 파일 맨 위 주석에 담당이 적혀 있다. 자세한 내용은 「네프 개발 프로세스」 PDF.
**하늘 = 필드(방 밖: 건물 밖, 복도, 경비, 카드키·문, CCTV, 시야, 보안실)**, **동건 = 미션과 게임 진행(접속, 창 틀, 방 미니게임 3개, 폭탄, 결과)**.

| 담당 | 파일 |
|---|---|
| 하늘 | common/MapData · server/FieldState, FieldLogic, GuardLogic · client/HallPanel, SecurityPanel, CctvPanel, Images, UiStyle · res/ · docs/UI_LAYOUT.md, docs/screens/ |
| 동건 | server/GameServer, MissionState, MissionLogic, OfficeLogic, BombLogic · client/GameClient, TopBar, StatusBar, ChatPanel, LobbyGame, WarehouseGame, OfficeGame, ExpertPanel, ResultPanel |
| 공용 | common/(MapData 제외) · server/UserService, GameState, TickThread · client/ListenNetwork · docs/PROTOCOL.md (틀은 동건, 하늘은 한 줄씩 추가) |

## 빌드와 실행 (JDK 17 이상 권장)
```
# 빌드 (프로젝트 폴더에서)
mkdir -p out
javac -encoding UTF-8 -d out $(find src -name "*.java")     # macOS / Linux
# Windows PowerShell:  javac -encoding UTF-8 -d out (Get-ChildItem -Recurse src -Filter *.java).FullName

# 실행: 서버를 먼저, 그다음 클라이언트를 2개
java -cp out server.GameServer
java -cp out client.GameClient
java -cp out client.GameClient

# Protocol 점검
javac -encoding UTF-8 -d out -cp out test/ProtocolCheck.java && java -cp out ProtocolCheck
```

맵 화면만 따로 보려면 서버 없이 `java -cp out client.HallPanel` (전문가 화면은 뒤에 `EXPERT`).

### 실행할 때 자주 막히는 것
- **`Address already in use`** (macOS): 맥의 AirPlay 수신이 5000번 포트를 쓴다. `lsof -i :5000`에 `ControlCe`가 보이면 시스템 설정 → 일반 → AirDrop 및 Handoff → "AirPlay 수신 모드"를 끈다. `java`가 보이면 예전에 켠 서버가 남은 것이니 그 서버를 끈다.
- **IntelliJ에서 클라이언트 2개 띄우기**: 실행 구성 편집 → `+` → 애플리케이션 → 메인 클래스 `client.GameClient`, 작업 디렉터리는 프로젝트 폴더 → 옵션 수정 → "여러 인스턴스 허용".
- **방향키가 안 먹을 때**: 맵을 한 번 클릭한다. 맵에서 Enter를 누르면 채팅 입력칸으로 가고, 채팅을 보내면 다시 맵으로 돌아온다.

한글이 콘솔에서 깨져 보이면 실행할 때 `java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out ...` 로 실행한다.

## 작업 규칙
- `src/common`은 규약이다. 명령이나 상수를 바꿀 때는 상대에게 먼저 알리고 `docs/PROTOCOL.md`도 같이 고친다.
- 역할은 기능별로 나눈다 (맵 담당 김하늘, 미션 담당 이동건). 각자 맡은 기능의 서버 코드와 화면을 같이 만들고, 자기 파일만 고친다.
- 같이 쓰는 파일(UserService, ListenNetwork, GameState, TickThread)에는 자기 명령이나 호출을 한 줄씩만 추가한다.
- 화면 크기, 색, 글꼴은 `client/UiStyle`의 상수를 쓴다. 바꿀 때는 `docs/UI_LAYOUT.md`도 같이 고친다.
- 이미지는 `res/images/`, 글꼴은 `res/fonts/`에서 불러온다. 프로젝트 폴더에서 실행해야 경로가 맞는다.
- 각자 브랜치에서 작업하고, 돌아가는 상태일 때만 `main`에 합친다.
- 커밋은 작은 단위로, 메시지는 무엇을 했는지 한 줄로 쓴다.
