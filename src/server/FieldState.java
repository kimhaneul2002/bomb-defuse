package server;

import common.MapData;
import common.Room;

/**
 * 담당: 하늘
 * 하는 일: 해체반 위치, 경비, 카드키, 문 잠금, CCTV 상태를 담는 데이터
 * 주차: 11주차(위치, 들어가 있는 방), 12주차(카드키, 경비), 13주차(CCTV)
 * GameState 안에서 하나를 들고 있다. UserService 스레드(해체반 이동)와 TickThread(경비)가
 * 같이 만지므로 값을 바꾸고 읽는 메서드는 synchronized.
 */
public class FieldState {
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

    // 13주차: CCTV

    /** 새 게임. 해체반은 건물 밖으로, 카드키는 없앤다. 경비는 처음 자리로. (들켰을 때는 catchIfInRange) */
    public synchronized void reset() {
        x = MapData.START_X;
        y = MapData.START_Y;
        inRoom = null;
        cardKey = false;
        gx = GuardLogic.START_X;
        gy = GuardLogic.START_Y;
        gdir = 1;
        laneTicks = GuardLogic.nextLaneTicks();
    }

    public synchronized int getX() { return x; }
    public synchronized int getY() { return y; }
    public synchronized Room getInRoom() { return inRoom; }
    public synchronized boolean hasCardKey() { return cardKey; }

    /** 경비 위치와 방향 한 번에: {x, y, dir} */
    public synchronized int[] getGuard() { return new int[]{gx, gy, gdir}; }

    /**
     * 한 칸 이동을 시도한다. 확인과 변경을 한 번에 해야 다른 스레드와 섞이지 않는다.
     * 옆 칸(상하좌우 1칸)이고, 걸을 수 있는 칸이고, 방 안이 아닐 때만 옮긴다.
     */
    public synchronized boolean tryMove(int nx, int ny) {
        if (inRoom != null) return false;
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
        if (r == Room.SECURITY) cardKey = true;
        return true;
    }

    /** 방에서 나온다. 해체반은 그 방 문 위에 선다. 나온 방을 돌려준다 (방 밖이면 null). */
    public synchronized Room exit() {
        Room r = inRoom;
        if (r == null) return null;
        inRoom = null;
        x = MapData.doorX(r);
        y = MapData.doorY(r);
        return r;
    }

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

    /**
     * 들킴 판정과 초기화를 한 번에 한다. 들켰으면 {해체반 x, y, 경비 x, y}, 아니면 null.
     * 해체반 이동(UserService 스레드)과 경비 이동(TickThread) 양쪽에서 부른다.
     * 확인과 초기화를 한 synchronized 안에서 해야, 두 스레드가 동시에 들킴을 보고 두 번 초기화하지 않는다.
     * 경비는 그 자리에서 계속 순찰한다.
     */
    public synchronized int[] catchIfInRange() {
        if (inRoom != null) return null;
        if (!GuardLogic.inRange(gx, gy, gdir, x, y)) return null;
        int[] at = {x, y, gx, gy};
        x = MapData.START_X;
        y = MapData.START_Y;
        cardKey = false;
        return at;
    }
}
