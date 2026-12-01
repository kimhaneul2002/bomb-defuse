package common;

/**
 * 서버와 클라이언트가 함께 쓰는 게임 상수.
 * 값을 바꾸고 싶으면 여기 한 곳만 고친다. (바꿀 때는 상대에게 알리기)
 */
public final class Constants {
    private Constants() {}

    // ---- 연결 ----
    public static final String DEFAULT_HOST = "127.0.0.1";
    public static final int PORT = 5000;
    public static final String CHARSET = "UTF-8";

    // ---- 게임 규칙 ----
    public static final int TIME_LIMIT_SEC = 420;   // 제한 시간 7분 (14주차: 10분 -> 7분)
    public static final int MAX_MISTAKES = 3;       // 실수 3번이면 실패
    public static final int WIRES_TO_COLLECT = 3;   // 모아야 하는 전선 수
    public static final int WIRES_ON_BOMB = 6;      // 폭탄에 달린 전선 수

    // ---- 미니게임 (13주차, 동건) ----
    public static final int OFFICE_TIME_SEC = 120;  // 사무실 회로 제한 시간 (방에 있을 때만 줄어든다)
    public static final int OFFICE_MAX_PRESS = 6;   // 사무실 회로 스위치를 누를 수 있는 횟수

    // ---- 맵 (칸 단위, 왼쪽 위가 (0,0)) ----
    public static final int MAP_W = 22;            // 피그마 기준 22칸 (24px 타일 x 22 = 528px)
    public static final int MAP_H = 16;
    public static final int HALL_TOP = 4;           // 복도 첫 줄 (y)
    public static final int HALL_ROWS = 8;          // 복도 줄 수 (y = 4 ~ 11)
    public static final int HALL_LEFT = 0;          // 복도 왼쪽 끝 (x)
    public static final int HALL_RIGHT = 21;        // 복도 오른쪽 끝 (x)

    // ---- 경비 ----
    public static final int GUARD_BODY = 1;         // 몸 1칸
    public static final int GUARD_LIGHT = 2;        // 불빛 2칸 (합쳐서 3칸이 판정 범위)
    public static final int GUARD_LANE_MIN_SEC = 8; // 줄 바꾸는 간격 (초)
    public static final int GUARD_LANE_MAX_SEC = 12;

    // ---- 해체반 시야 ----
    public static final int VISION_RADIUS = 2;      // 해체반 화면에서 보이는 칸 수 (13주차: 5 -> 2)

    // ---- CCTV ----
    public static final int CCTV_COUNT = 2;         // 방 입구 3곳 중 무작위 2곳
    public static final int CCTV_OFF_SEC = 5;       // 끄는 시간
    public static final int CCTV_COOLDOWN_SEC = 20; // 다시 끌 수 있기까지

    // ---- 서버 tick ----
    public static final int TICK_MS = 500;          // 0.5초마다 갱신
}
