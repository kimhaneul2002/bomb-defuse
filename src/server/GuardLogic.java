package server;

import common.Constants;

import java.util.Random;

/**
 * 담당: 하늘
 * 하는 일: 경비 순찰(양옆으로 오가기, 8~12초마다 줄 바꾸기), 들킴 판정 범위(몸 1칸 + 손전등 2칸)
 * 주차: 12주차
 * TickThread가 0.5초마다 부른다. 경비 위치 값은 FieldState에 있고, 여기는 계산만 한다.
 */
public final class GuardLogic {
    private GuardLogic() {}

    private static final Random RANDOM = new Random();

    /** 처음 경비 자리 */
    public static final int START_X = 3, START_Y = Constants.HALL_TOP + 3;   // (3, 7)

    /** 다음 줄 바꾸기까지 걸리는 tick 수 (8~12초) */
    public static int nextLaneTicks() {
        int sec = Constants.GUARD_LANE_MIN_SEC
                + RANDOM.nextInt(Constants.GUARD_LANE_MAX_SEC - Constants.GUARD_LANE_MIN_SEC + 1);
        return sec * 1000 / Constants.TICK_MS;
    }

    /** 지금 줄과 다른 복도 줄 하나를 고른다 */
    public static int randomOtherLane(int now) {
        int lane;
        do {
            lane = Constants.HALL_TOP + RANDOM.nextInt(Constants.HALL_ROWS);
        } while (lane == now);
        return lane;
    }

    /** 양옆 끝에 닿으면 방향을 바꾼다. 방향 dir 은 +1(오른쪽) 또는 -1(왼쪽) */
    public static int bounce(int x, int dir) {
        int nx = x + dir;
        if (nx < Constants.HALL_LEFT || nx > Constants.HALL_RIGHT) return -dir;
        return dir;
    }

    /**
     * (px, py)가 경비 판정 범위 안인가.
     * 몸 1칸(gx, gy) + 바라보는 쪽 손전등 2칸. 같은 줄에서만 본다.
     */
    public static boolean inRange(int gx, int gy, int dir, int px, int py) {
        if (py != gy) return false;
        for (int i = 0; i <= Constants.GUARD_LIGHT; i++) {
            if (px == gx + dir * i) return true;
        }
        return false;
    }
}
