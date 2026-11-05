# 폭탄 해체 협동 게임 (COOP DEFUSE)

네트워크프로그래밍 기말 텀프로젝트. Java, java.net 소켓(TCP), Swing, 멀티스레드.
서버 1개와 클라이언트 2개(해체반, 전문가)가 서버를 거쳐 메시지를 주고받는 2인 협동 게임이다.

## 폴더 구조
```
src/
├─ common/   서버·클라이언트가 같이 쓰는 것 (Protocol, Constants, Role, Room, WireColor, GamePhase)
├─ server/   서버 (GameServer, UserService, GameState, TickThread)
└─ client/   클라이언트 (GameClient, ListenNetwork)
docs/PROTOCOL.md   메시지 규격 표
test/ProtocolCheck.java   Protocol 점검 프로그램
```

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

한글이 콘솔에서 깨져 보이면 실행할 때 `java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out ...` 로 실행한다.

## 작업 규칙
- `src/common`은 규약이다. 명령이나 상수를 바꿀 때는 상대에게 먼저 알리고 `docs/PROTOCOL.md`도 같이 고친다.
- 자기 담당 폴더(`server/` 또는 `client/`)만 고친다.
- 각자 브랜치에서 작업하고, 돌아가는 상태일 때만 `main`에 합친다.
- 커밋은 작은 단위로, 메시지는 무엇을 했는지 한 줄로 쓴다.
