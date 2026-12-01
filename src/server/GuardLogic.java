package server;

import common.Constants;

import java.util.Random;

/**
 * 담당: 하늘
 * 하는 일: 경비 순찰(옆으로 직진, 끝에서 돌아서기, 8~12초마다 위나 아래로 한 줄), 들킴 판정 범위(몸 1칸 + 손전등 2칸)
 * 주차: 12주차
 * TickThread가 0.5초마다 부른다. 경비 위치 값은 FieldState에 있고, 여기는 계산만 한다.
 */
public final class GuardLogic {
    private GuardLogic() {}

    private static final Random RANDOM = new Random();

    /** 경비가 다니는 줄: 칸막이 벽 사이 가운데 4줄 (y 6~9) */
    public static final int LANE_TOP = Constants.HALL_TOP + 2, LANE_BOTTOM = Constants.HALL_TOP + 5;

    /** 처음 경비 자리 */
    public static final int START_X = 3, START_Y = Constants.HALL_TOP + 3;   // (3, 7)

    /** 다음 줄 바꾸기까지 걸리는 tick 수 (8~12초) */
    public static int nextLaneTicks() {
        int sec = Constants.GUARD_LANE_MIN_SEC
                + RANDOM.nextInt(Constants.GUARD_LANE_MAX_SEC - Constants.GUARD_LANE_MIN_SEC + 1);
        return sec * 1000 / Constants.TICK_MS;
    }

    /** 위나 아래로 한 줄. 경비 구역 맨 위 줄이면 아래로, 맨 아래 줄이면 위로만 간다. */
    public static int nextLane(int now) {
        int top = LANE_TOP, bottom = LANE_BOTTOM;
        if (now <= top) return now + 1;
        if (now >= bottom) return now - 1;
        return RANDOM.nextBoolean() ? now + 1 : now - 1;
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
