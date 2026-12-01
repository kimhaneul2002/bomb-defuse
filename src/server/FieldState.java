package server;

import common.Constants;
import common.MapData;
import common.Room;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 담당: 하늘
 * 하는 일: 해체반 위치, 경비, 카드키, 문 잠금, CCTV 상태를 담는 데이터
 * 주차: 11주차(위치, 들어가 있는 방), 12주차(카드키, 경비), 13주차(CCTV)
 * GameState 안에서 하나를 들고 있다. UserService 스레드(해체반 이동, 전문가 CCTV 끄기)와
 * TickThread(경비, CCTV 시간)가 같이 만지므로 값을 바꾸고 읽는 메서드는 synchronized.
 */
public class FieldState {
    private static final int TICKS_PER_SEC = 1000 / Constants.TICK_MS;

    // ---- 해체반 ----
    private int x = MapData.START_X;
    private int y = MapData.START_Y;
    private Room inRoom = null;   // 복도·건물 밖이면 null

    // ---- 카드키 (없으면 로비, 창고, 사무실 문이 잠겨 있다) ----
    private boolean cardKey = false;

    // ---- 경비 ----
    private int gx = GuardLogic.START_X;
    private int gy = GuardLogic.START_Y;
    private int gdir = 1;                              // +1 오른쪽, -1 왼쪽
    private int laneTicks = GuardLogic.nextLaneTicks(); // 줄 바꾸기까지 남은 tick

    // ---- CCTV (번호 0, 1 = 화면의 1번, 2번) ----
    private final Room[] cctvRoom = new Room[Constants.CCTV_COUNT];   // 감시하는 방 입구
    private final int[] offTicks = new int[Constants.CCTV_COUNT];     // 꺼져 있는 남은 tick (0이면 켜짐)
    private final int[] coolTicks = new int[Constants.CCTV_COUNT];    // 다시 끌 수 있기까지 남은 tick
    private int blocked = -1;   // 방에서 나왔는데 켜진 CCTV 앞이라 못 움직이는 중이면 그 CCTV 번호

    public FieldState() {
        placeCctv();
    }

    /** 새 게임. 해체반은 건물 밖으로, 카드키는 없앤다. 경비는 처음 자리로. CCTV 위치는 새로 뽑는다. */
    public synchronized void reset() {
        x = MapData.START_X;
        y = MapData.START_Y;
        inRoom = null;
        cardKey = false;
        gx = GuardLogic.START_X;
        gy = GuardLogic.START_Y;
        gdir = 1;
        laneTicks = GuardLogic.nextLaneTicks();
        placeCctv();
    }

    /** 로비·창고·사무실 입구 3곳 중 2곳을 무작위로 고른다. 번호는 왼쪽부터. 모두 켜진 상태로. */
    private void placeCctv() {
        List<Room> rooms = new ArrayList<>(List.of(Room.LOBBY, Room.WAREHOUSE, Room.OFFICE));
        Collections.shuffle(rooms);
        List<Room> pick = new ArrayList<>(rooms.subList(0, Constants.CCTV_COUNT));
        pick.sort(null);   // enum 순서 = 왼쪽부터
        for (int i = 0; i < Constants.CCTV_COUNT; i++) {
            cctvRoom[i] = pick.get(i);
            offTicks[i] = 0;
            coolTicks[i] = 0;
        }
        blocked = -1;
    }

    public synchronized int getX() { return x; }
    public synchronized int getY() { return y; }
    public synchronized Room getInRoom() { return inRoom; }
    public synchronized boolean hasCardKey() { return cardKey; }

    /** 경비 위치와 방향 한 번에: {x, y, dir} */
    public synchronized int[] getGuard() { return new int[]{gx, gy, gdir}; }

    /**
     * 한 칸 이동을 시도한다. 확인과 변경을 한 번에 해야 다른 스레드와 섞이지 않는다.
     * 옆 칸(상하좌우 1칸)이고, 걸을 수 있는 칸이고, 방 안이 아니고, CCTV 앞에 막혀 있지 않을 때만 옮긴다.
     */
    public synchronized boolean tryMove(int nx, int ny) {
        if (inRoom != null || blocked >= 0) return false;
        if (Math.abs(nx - x) + Math.abs(ny - y) != 1) return false;
        if (!MapData.isWalkable(nx, ny)) return false;
        x = nx;
        y = ny;
        return true;
    }

    /** 방에 들어간다. 그 방 문 위에 서 있고 방 밖일 때만. 보안실이면 카드키를 얻는다. */
    public synchronized boolean enter(Room r) {
        if (inRoom != null) return false;
        if (x != MapData.doorX(r) || y != MapData.doorY(r)) return false;
        inRoom = r;
        blocked = -1;   // 막혀 있다가 다시 방으로 들어간 경우
        if (r == Room.SECURITY) cardKey = true;
        return true;
    }

    /**
     * 방에서 나온다. 해체반은 그 방 문 위에 선다. 나온 방을 돌려준다 (방 밖이면 null).
     * 그 문을 보는 CCTV가 켜져 있으면 들키지는 않지만, 전문가가 끌 때까지 움직이지 못한다 (blocked).
     */
    public synchronized Room exit() {
        Room r = inRoom;
        if (r == null) return null;
        inRoom = null;
        x = MapData.doorX(r);
        y = MapData.doorY(r);
        int n = cctvOf(r);
        if (n >= 0 && offTicks[n] == 0) blocked = n;
        return r;
    }

    /** CCTV 앞에 막혀 있으면 그 번호(0부터), 아니면 -1 */
    public synchronized int getBlocked() { return blocked; }

    /**
     * 경비를 한 칸 움직인다. (TickThread, 0.5초마다)
     * 평소에는 바라보는 쪽으로 직진하고 끝에 닿으면 돌아선다.
     * 줄 바꿀 때가 되면 그 tick 에는 옆으로 가지 않고 위나 아래로 한 줄만 옮긴다.
     * 어느 경우든 한 번에 한 칸만 움직인다. (처음에는 먼 줄로 순간이동해서 해체반 옆에 갑자기 나타났다)
     */
    public synchronized void moveGuard() {
        if (--laneTicks <= 0) {
            gy = GuardLogic.nextLane(gy);
            laneTicks = GuardLogic.nextLaneTicks();
            return;
        }
        gdir = GuardLogic.bounce(gx, gdir);
        gx += gdir;
    }

    // ================= CCTV =================

    /** 그 방 입구를 보는 CCTV 번호(0부터), 없으면 -1 */
    private int cctvOf(Room r) {
        for (int i = 0; i < Constants.CCTV_COUNT; i++) if (cctvRoom[i] == r) return i;
        return -1;
    }

    /**
     * CCTV 감시 범위: 문 바로 앞 복도 줄의 가로 3칸 (문 x-1 ~ x+1, y = MapData.frontY).
     * 문에 들어가려면 반드시 이 줄을 지나야 한다.
     * (px, py)를 보고 있는 켜진 CCTV 번호, 없으면 -1.
     */
    private int watchingCctv(int px, int py) {
        for (int i = 0; i < Constants.CCTV_COUNT; i++) {
            if (offTicks[i] > 0) continue;
            int cx = MapData.doorX(cctvRoom[i]), cy = MapData.frontY(cctvRoom[i]);
            if (py == cy && Math.abs(px - cx) <= 1) return i;
        }
        return -1;
    }

    /** 전문가가 CCTV 끄기를 눌렀을 때 결과 */
    public enum OffResult { OK, COOLDOWN, NO_SUCH }

    /**
     * CCTV n(0부터)을 끈다. 다시 끌 수 있는지 확인하고 끄는 것을 한 번에 한다.
     * (확인과 변경을 따로 하면 버튼을 빠르게 두 번 눌렀을 때 둘 다 통과할 수 있다)
     * 이 CCTV 때문에 막혀 있던 해체반은 움직일 수 있게 된다.
     */
    public synchronized OffResult cctvOff(int n) {
        if (n < 0 || n >= Constants.CCTV_COUNT) return OffResult.NO_SUCH;
        if (coolTicks[n] > 0) return OffResult.COOLDOWN;
        offTicks[n] = Constants.CCTV_OFF_SEC * TICKS_PER_SEC;
        coolTicks[n] = Constants.CCTV_COOLDOWN_SEC * TICKS_PER_SEC;   // 끈 순간부터 20초
        if (blocked == n) blocked = -1;
        return OffResult.OK;
    }

    /** CCTV 시간을 한 tick 줄인다. 다시 켜진 CCTV가 있으면 true. (TickThread) */
    public synchronized boolean tickCctv() {
        boolean turnedOn = false;
        for (int i = 0; i < Constants.CCTV_COUNT; i++) {
            if (offTicks[i] > 0 && --offTicks[i] == 0) turnedOn = true;
            if (coolTicks[i] > 0) coolTicks[i]--;
        }
        return turnedOn;
    }

    /**
     * CCTV 상태 한 번에: [번호][방 ordinal, 켜짐(1)/꺼짐(0), 꺼진 남은 초, 재사용까지 남은 초]
     * 초는 올림 (0.5초 남았으면 1초).
     */
    public synchronized int[][] getCctv() {
        int[][] s = new int[Constants.CCTV_COUNT][];
        for (int i = 0; i < Constants.CCTV_COUNT; i++) {
            s[i] = new int[]{cctvRoom[i].ordinal(), offTicks[i] == 0 ? 1 : 0,
                    (offTicks[i] + TICKS_PER_SEC - 1) / TICKS_PER_SEC,
                    (coolTicks[i] + TICKS_PER_SEC - 1) / TICKS_PER_SEC};
        }
        return s;
    }

    public synchronized Room getCctvRoom(int n) { return cctvRoom[n]; }

    // ================= 들킴 =================

    /** 들킴 원인: 경비 */
    public static final int BY_GUARD = -1;

    /**
     * 들킴 판정과 초기화를 한 번에 한다. 들켰으면 {해체반 x, y, 경비 x, y, 원인}, 아니면 null.
     * 원인은 BY_GUARD 또는 CCTV 번호(0부터).
     * 해체반 이동(UserService 스레드)과 경비·CCTV 시간(TickThread) 양쪽에서 부른다.
     * 확인과 초기화를 한 synchronized 안에서 해야, 두 스레드가 동시에 들킴을 보고 두 번 초기화하지 않는다.
     * 들키면 카드키와 CCTV(위치, 시간)도 처음으로. 경비는 그 자리에서 계속 순찰한다.
     */
    public synchronized int[] catchIfInRange() {
        if (inRoom != null) return null;
        int cause;
        if (GuardLogic.inRange(gx, gy, gdir, x, y)) {
            cause = BY_GUARD;
        } else {
            int n = watchingCctv(x, y);
            if (n < 0 || n == blocked) return null;   // 막혀서 기다리는 중에는 CCTV에 안 들킨다
            cause = n;
        }
        int[] at = {x, y, gx, gy, cause};
        x = MapData.START_X;
        y = MapData.START_Y;
        cardKey = false;
        placeCctv();
        return at;
    }
}
