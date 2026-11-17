# UI_LAYOUT

피그마 "폭탄해체협동게임-심플버전" 기준. 게임 창은 피그마 프레임의 **한쪽 화면(DEFUSER 또는 EXPERT) 하나**다.
프레임 위쪽 라벨과 아래쪽 설명 바(STATE / NETWORK)는 문서용이라 구현하지 않는다.

## 1. 창과 영역 크기 (px)

| 영역 | 크기 | 비고 |
|---|---|---|
| 게임 창 전체 | 888 x 740 | 크기 고정 (`setResizable(false)`) |
| 제목줄 | 888 x 74 | 왼쪽: 역할/위치 라벨 + 제목, 오른쪽: 남은 시간 |
| 맵 영역 | 568 x 430 | 복도 맵 또는 방 화면(미니게임, 매뉴얼)이 들어감 |
| 오른쪽 정보 칸 | 248 x 430 | 해체반: OBJECTIVE, CONTROLS / 전문가: SURVEILLANCE(CCTV) |
| 상태 줄 | 840 x 66 | 카드키, 로비, 창고, 사무실, 전선 n/3, 실수 n/3 |
| 채팅(TEAM COMMS) | 840 x 94 | 기록 2~3줄 + 입력칸 + 전송 버튼 |

- 바깥 여백 24, 맵 영역과 오른쪽 정보 칸 사이 간격 24, 위아래 영역 사이 간격 약 24
- Swing 배치: `BorderLayout`
  - NORTH: 제목줄 (`TopBar`)
  - CENTER: 맵 영역 + 오른쪽 정보 칸 (가로로 나란히)
  - SOUTH: 상태 줄 + 채팅 (`ChatPanel`)
- 전문가 화면은 제목줄 아래에 탭 "매뉴얼 | 관제"가 있다 (06~08, 06-B). 해체반이 방에 있을 때만 보이고, 복도에 있을 때는 관제 화면만 쓴다.

## 2. 색

| 이름 | 코드 | 쓰는 곳 |
|---|---|---|
| BG | #081420 | 창 배경 |
| PANEL | #17283A | 패널, 입력칸 |
| LINE | #31465A | 테두리, 비활성 버튼, 격자 |
| ACCENT | #D5FF5F | 주요 버튼, 선택 탭, 타이머, 완료 표시 |
| INFO | #79CFFF | 전문가 쪽 강조, 보조 버튼 |
| DANGER | #FF7474 | 들킴, 실수, 잠김, 실패 |

코드에서는 `src/client/UiStyle.java`의 상수(`UiStyle.BG` 등)를 쓴다. 크기도 같은 파일에 있다.

## 3. 글꼴

| 용도 | 글꼴 | 크기 |
|---|---|---|
| 본문, 제목 | Noto Sans KR | 16 / 18 / 24 / 32 |
| 타이머, 좌표, 메시지 예시, 작은 라벨 | IBM Plex Mono | 12~16 |

- 글꼴 파일을 `res/fonts/`에 넣으면 `UiStyle.sans()`, `UiStyle.mono()`가 불러온다. 없으면 `Dialog`, `Monospaced`로 대체.
- 두 글꼴 모두 무료(SIL OFL). 발표 자료에 출처를 적는다.

## 4. 이미지 파일 (res/images/)

피그마 13번 Game asset kit에서 1x PNG, 투명 배경으로 내보낸다. 파일 이름은 영어 소문자. 같은 표가 `res/images/README.md`에도 있다.

| 파일 | 피그마 이름 |
|---|---|
| defuser_down.png / defuser_up.png / defuser_left.png / defuser_right.png | 해체반 · 정면 / 위 / 좌측 / 우측 |
| guard_down.png / guard_up.png / guard_left.png / guard_right.png | 경비 · 아래 / 위 / 좌측 / 순찰 |
| cctv.png | CCTV |
| door_closed.png / door_open.png | 출입문 / 문 · 열림 |
| lamp.png | 신호 램프 |
| floor_a.png / floor_b.png / wall.png | 바닥 A / 바닥 B / 벽면 (72 x 72) |
| zone_safe.png / zone_watch.png / zone_light.png | 안전 구역 / 감시 구역 / 손전등 범위 (72 x 72) |
| wire_red.png ~ wire_white.png | 전선 6색 |
| keyart.png | 폭탄 키 아트 (720 x 480, 접속·브리핑 화면) |

- 타일 원본은 72 x 72. 맵에 그릴 때 코드에서 줄인다 (`drawImage(img, x, y, TILE, TILE, null)`).
- 맵 타일은 **24px** (`UiStyle.TILE`). 원본 72px의 정확히 1/3이라 줄여도 깨지지 않는다.
- 복도 격자는 가로 22칸 x 세로 8줄 = 528 x 192px (`Constants.MAP_W` = 22). 맵 영역 568 x 430 안에 가운데로 놓는다.
- 맵 전체는 22 x 16칸: 위 4줄(방 문 3개: 로비, 창고, 사무실), 가운데 8줄(복도), 아래 4줄(보안실, 서버실, 건물 밖).
- 방 3개 위 카드는 각각 168px 폭(7칸), 사이 간격 12px. 아래 카드도 같다.
- 실제 칸 배치는 `common/MapData.java`가 기준이다 (11주차 확정).
  - y 0~2: 로비(x 0~6), 창고(x 8~14), 사무실(x 15~21)
  - y 3: 위쪽 문 (x 3 로비, x 11 창고, x 18 사무실)
  - y 4~11: 복도
  - y 12: 아래쪽 문 (x 3 보안실, x 11 서버실(해체반 못 감), x 18 건물 밖 출입구)
  - y 13~15: 보안실(x 0~6), 서버실(x 8~14), 건물 밖(x 15~21, 걸을 수 있음). 시작 지점 (18, 14)
- 맵(528 x 384)은 맵 영역 568 x 430 가운데에 놓는다 (왼쪽 20, 위 23 여백).

## 5. 정한 규칙

- 해체반 시야: 마름모 모양, |dx| + |dy| <= 5 인 칸만 보인다.
- 에셋 킷의 "전선을 자를까요?" 확인 창은 1순위에서 빼고, 시간이 되면 넣는다.
- 01 브리핑의 "준비 완료"는 `/ready` 메시지로 보낸다 (PROTOCOL.md에 추가).
