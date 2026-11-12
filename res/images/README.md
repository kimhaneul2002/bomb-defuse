# res/images

피그마 13번 Game asset kit에서 1x PNG, 투명 배경으로 내보내 이 폴더에 넣는다. 파일 이름은 아래 표 그대로 (영어 소문자).
코드에서는 `ImageIO.read(new File("res/images/파일명"))`로 불러온다. 프로젝트 폴더에서 실행해야 경로가 맞는다.

| 파일 | 피그마 이름 | 쓰는 곳 |
|---|---|---|
| defuser_down.png | 해체반 · 정면 | 복도 맵 |
| defuser_up.png | 해체반 · 위 | 복도 맵 |
| defuser_left.png | 해체반 · 좌측 | 복도 맵 |
| defuser_right.png | 해체반 · 우측 | 복도 맵 |
| guard_down.png | 경비 · 아래 | 복도 맵 |
| guard_up.png | 경비 · 위 | 복도 맵 |
| guard_left.png | 경비 · 좌측 | 복도 맵 |
| guard_right.png | 경비 · 순찰 | 복도 맵 |
| cctv.png | CCTV | 전문가 관제 맵 |
| door_closed.png | 출입문 | 복도 맵 |
| door_open.png | 문 · 열림 | 복도 맵 |
| lamp.png | 신호 램프 | 창고 모스 |
| floor_a.png | 바닥 A (72x72) | 복도 맵 |
| floor_b.png | 바닥 B (72x72) | 복도 맵 |
| wall.png | 벽면 (72x72) | 복도 맵 |
| zone_safe.png | 안전 구역 (72x72) | 복도 맵 |
| zone_watch.png | 감시 구역 (72x72) | CCTV 범위 |
| zone_light.png | 손전등 범위 (72x72) | 경비 범위 |
| wire_red.png | 전선 빨강 | 폭탄, 상태 줄 |
| wire_blue.png | 전선 파랑 | 폭탄, 상태 줄 |
| wire_yellow.png | 전선 노랑 | 폭탄, 상태 줄 |
| wire_green.png | 전선 초록 | 폭탄, 상태 줄 |
| wire_purple.png | 전선 보라 | 폭탄, 상태 줄 |
| wire_white.png | 전선 흰색 | 폭탄, 상태 줄 |
| keyart.png | 폭탄 키 아트 (720x480) | 접속, 브리핑 화면 |

이미지가 아직 없을 때는 같은 자리에 색 사각형을 그려서 개발한다. 이미지 파일이 없어도 게임이 돌아가야 한다.
