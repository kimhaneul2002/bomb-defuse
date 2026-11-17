package server;

import common.MapData;
import common.Room;

/**
 * 담당: 하늘
 * 하는 일: 해체반 위치, 경비, 카드키, 문 잠금, CCTV 상태를 담는 데이터
 * 주차: 11~13주차 (11주차: 위치와 지금 들어가 있는 방)
 * GameState 안에서 하나를 들고 있다. UserService 스레드와 TickThread가 같이 만지므로
 * 값을 바꾸고 읽는 메서드는 synchronized.
 */
public class FieldState {
    private int x = MapData.START_X;
    private int y = MapData.START_Y;
    private Room inRoom = null;   // 복도·건물 밖이면 null

    // 12주차: 카드키, 문 잠금, 경비 / 13주차: CCTV

    /** 새 게임 또는 들켰을 때. 건물 밖 시작 지점으로 돌린다. */
    public synchronized void reset() {
        x = MapData.START_X;
        y = MapData.START_Y;
        inRoom = null;
    }

    public synchronized int getX() { return x; }
    public synchronized int getY() { return y; }
    public synchronized Room getInRoom() { return inRoom; }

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

    /** 방에 들어간다. 그 방 문 위에 서 있고 방 밖일 때만. */
    public synchronized boolean enter(Room r) {
        if (inRoom != null) return false;
        if (x != MapData.doorX(r) || y != MapData.doorY(r)) return false;
        inRoom = r;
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
}
