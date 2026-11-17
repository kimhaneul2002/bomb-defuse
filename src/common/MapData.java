package common;

/**
 * 담당: 하늘
 * 하는 일: 지도 칸 정보(건물 밖, 복도, 벽, 문 위치). 서버와 클라이언트가 둘 다 읽기만 한다.
 * 주차: 11주차
 * 크기는 Constants(MAP_W 22 x MAP_H 16, 복도 y 4~11)를 따른다.
 *
 *  y 0~2   위쪽 방 3개 (로비, 창고, 사무실)       - 들어갈 수 없는 칸, 그림만
 *  y 3     벽. 방 문 3개 (x 3, 11, 18)
 *  y 4~11  복도 (8줄)
 *  y 12    벽. 보안실 문, 서버실 문, 건물 밖 출입구 (x 3, 11, 18)
 *  y 13~15 아래쪽: 보안실, 서버실 (들어갈 수 없는 칸), 건물 밖 (걸을 수 있음, 시작 지점)
 */
public final class MapData {
    private MapData() {}

    // ---- 칸 종류 ----
    public static final int WALL = 0;     // 벽 (못 지나감)
    public static final int HALL = 1;     // 복도
    public static final int DOOR = 2;     // 방 문 (문 위에서 E로 입장)
    public static final int BLOCK = 3;    // 방 안 (지도에서는 상자로만 그림)
    public static final int OUTSIDE = 4;  // 건물 밖 (걸을 수 있음)

    // ---- 문 x 위치 (왼쪽, 가운데, 오른쪽) ----
    public static final int COL_LEFT = 3, COL_MID = 11, COL_RIGHT = 18;
    public static final int TOP_DOOR_Y = Constants.HALL_TOP - 1;                        // 3
    public static final int BOTTOM_DOOR_Y = Constants.HALL_TOP + Constants.HALL_ROWS;    // 12

    // ---- 시작(리스폰) 지점: 건물 밖 ----
    public static final int START_X = COL_RIGHT, START_Y = 14;

    /** 지도에 상자로 그리는 구역. 방이 아닌 '건물 밖'은 room 이 null. */
    public static final class Block {
        public final String name;
        public final Room room;
        public final int x, y, w, h;

        Block(String name, Room room, int x, int y, int w, int h) {
            this.name = name; this.room = room; this.x = x; this.y = y; this.w = w; this.h = h;
        }
    }

    public static final Block[] BLOCKS = {
        new Block("로비",   Room.LOBBY,     0, 0, 7, 3),
        new Block("창고",   Room.WAREHOUSE, 8, 0, 7, 3),
        new Block("사무실", Room.OFFICE,   15, 0, 7, 3),
        new Block("보안실", Room.SECURITY,  0, 13, 7, 3),
        new Block("서버실", Room.SERVER,    8, 13, 7, 3),
        new Block("건물 밖", null,         15, 13, 7, 3),
    };

    private static final int[][] TILES = build();

    private static int[][] build() {
        int[][] t = new int[Constants.MAP_H][Constants.MAP_W];   // 처음엔 모두 WALL(0)
        for (int y = 0; y < Constants.MAP_H; y++) {
            for (int x = 0; x < Constants.MAP_W; x++) {
                if (y >= Constants.HALL_TOP && y < BOTTOM_DOOR_Y) t[y][x] = HALL;
            }
        }
        for (Block b : BLOCKS) {
            int kind = (b.room == null) ? OUTSIDE : BLOCK;
            for (int y = b.y; y < b.y + b.h; y++)
                for (int x = b.x; x < b.x + b.w; x++) t[y][x] = kind;
        }
        // 문 6개
        for (int x : new int[]{COL_LEFT, COL_MID, COL_RIGHT}) {
            t[TOP_DOOR_Y][x] = DOOR;
            t[BOTTOM_DOOR_Y][x] = DOOR;
        }
        return t;
    }

    public static boolean inMap(int x, int y) {
        return x >= 0 && y >= 0 && x < Constants.MAP_W && y < Constants.MAP_H;
    }

    /** 칸 종류. 지도 밖이면 WALL. */
    public static int tile(int x, int y) {
        return inMap(x, y) ? TILES[y][x] : WALL;
    }

    /** 해체반이 설 수 있는 칸인가. 서버실 문은 해체반이 못 간다. */
    public static boolean isWalkable(int x, int y) {
        int k = tile(x, y);
        if (k == HALL || k == OUTSIDE) return true;
        if (k == DOOR) return doorAt(x, y) != Room.SERVER;
        return false;
    }

    /** 그 칸이 방 문이면 그 방, 아니면 null. (건물 밖 출입구는 null) */
    public static Room doorAt(int x, int y) {
        if (tile(x, y) != DOOR) return null;
        if (y == TOP_DOOR_Y) {
            if (x == COL_LEFT) return Room.LOBBY;
            if (x == COL_MID) return Room.WAREHOUSE;
            return Room.OFFICE;
        }
        if (x == COL_LEFT) return Room.SECURITY;
        if (x == COL_MID) return Room.SERVER;
        return null;   // 건물 밖 출입구
    }

    /** 방 문 x 좌표 */
    public static int doorX(Room r) {
        switch (r) {
            case LOBBY: case SECURITY: return COL_LEFT;
            case WAREHOUSE: case SERVER: return COL_MID;
            default: return COL_RIGHT;
        }
    }

    /** 방 문 y 좌표 */
    public static int doorY(Room r) {
        return (r == Room.SECURITY || r == Room.SERVER) ? BOTTOM_DOOR_Y : TOP_DOOR_Y;
    }

    /** 화면에 쓰는 한글 방 이름 */
    public static String nameOf(Room r) {
        for (Block b : BLOCKS) if (b.room == r) return b.name;
        return String.valueOf(r);
    }
}
