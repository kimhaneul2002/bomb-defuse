package common;

/**
 * 담당: 하늘
 * 하는 일: 지도 칸 정보(건물 밖, 복도, 벽, 문 위치). 서버와 클라이언트가 둘 다 읽기만 한다.
 * 주차: 11주차
 * 크기는 Constants(MAP_W 22 x MAP_H 16, 복도 y 4~11)를 따른다.
 *
 *  y 0~2   위쪽: 로비, 서버실, 사무실             - 들어갈 수 없는 칸, 그림만 (14주차: 창고와 서버실 자리 바꿈)
 *  y 3     벽. 방 문 3개 (x 3, 11, 18)
 *  y 4~11  복도 (8줄)
 *  y 12    벽. 보안실 문, 서버실 문, 건물 밖 출입구 (x 3, 11, 18)
 *  y 13~15 아래쪽: 보안실, 창고 (들어갈 수 없는 칸), 건물 밖 (걸을 수 있음, 시작 지점)
 *  복도 안: 칸막이 벽과 사무실 소품 (DECOS)
 */
public final class MapData {
    private MapData() {}

    // ---- 칸 종류 ----
    public static final int WALL = 0;     // 벽 (못 지나감)
    public static final int HALL = 1;     // 복도
    public static final int DOOR = 2;     // 방 문 (문 위에서 E로 입장)
    public static final int BLOCK = 3;    // 방 안 (지도에서는 상자로만 그림)
    public static final int OUTSIDE = 4;  // 건물 밖 (걸을 수 있음)
    public static final int PARTITION = 5;  // 복도 안 칸막이 벽 (못 지나감, 진한 색)
    public static final int DECO = 6;     // 복도 안 장식 겸 방해물 (못 지나감, 그림)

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
        new Block("서버실", Room.SERVER,    8, 0, 7, 3),
        new Block("사무실", Room.OFFICE,   15, 0, 7, 3),
        new Block("보안실", Room.SECURITY,  0, 13, 7, 3),
        new Block("창고",   Room.WAREHOUSE, 8, 13, 7, 3),
        new Block("건물 밖", null,         15, 13, 7, 3),
    };

    /**
     * 복도 안 물건 (14주차): 칸막이 벽과 사무실 소품. 모두 해체반이 지나갈 수 없다.
     * 그림 한 장이 w x h 칸을 덮고, 실제로 막는 칸은 cells (그림 왼쪽 위 기준 dx, dy).
     * 경비 줄(y 6~9)과 문 앞 3칸은 비워 둔다. 가운데 4줄은 끝까지 이어진다.
     */
    public static final class Deco {
        public final String image;
        public final int x, y, w, h;
        public final boolean wall;     // 칸막이 벽이면 true (진한 색), 소품이면 false
        public final boolean flip;     // 좌우 뒤집어 그리기
        public final int[][] cells;

        Deco(String image, int x, int y, int w, int h, boolean wall, boolean flip, int[][] cells) {
            this.image = image; this.x = x; this.y = y; this.w = w; this.h = h;
            this.wall = wall; this.flip = flip; this.cells = cells;
        }

        /** 한 칸짜리 소품 */
        static Deco item(String image, int x, int y) {
            return new Deco(image, x, y, 1, 1, false, false, new int[][]{{0, 0}});
        }

        /** 세로 벽 (h칸) */
        static Deco vWall(int x, int y, int h) {
            int[][] c = new int[h][];
            for (int i = 0; i < h; i++) c[i] = new int[]{0, i};
            return new Deco("wall_v.png", x, y, 1, h, true, false, c);
        }

        /** 가로 벽 (w칸) */
        static Deco hWall(int x, int y, int w) {
            int[][] c = new int[w][];
            for (int i = 0; i < w; i++) c[i] = new int[]{i, 0};
            return new Deco("wall_h.png", x, y, w, 1, true, false, c);
        }

        /** ㄴ자 모서리 벽 (2x2 중 3칸). flip 이면 ㄴ을 좌우로 뒤집은 모양 */
        static Deco corner(int x, int y, boolean flip) {
            int[][] c = flip ? new int[][]{{1, 0}, {1, 1}, {0, 1}} : new int[][]{{0, 0}, {0, 1}, {1, 1}};
            return new Deco("wall_corner.png", x, y, 2, 2, true, flip, c);
        }
    }

    public static final Deco[] DECOS = {
        // ---- 칸막이 벽: x 7, 14 에 위아래로 (가운데 4줄만 이어짐) ----
        Deco.vWall(7, 4, 2),
        Deco.vWall(14, 4, 2),
        Deco.corner(7, 10, false),          // (7,10) (7,11) (8,11)
        Deco.corner(13, 10, true),          // (14,10) (14,11) (13,11)
        Deco.hWall(0, 5, 2),                // 로비 앞 낮은 벽
        Deco.hWall(20, 5, 2),               // 사무실 앞 낮은 벽
        // ---- 사무실 소품 ----
        Deco.item("deco_plant.png", 0, 4),
        Deco.item("deco_cooler.png", 5, 4),
        Deco.item("deco_printer.png", 8, 4),
        Deco.item("deco_plant.png", 13, 4),
        Deco.item("deco_printer.png", 15, 4),
        Deco.item("deco_cooler.png", 21, 4),
        Deco.item("deco_plant.png", 0, 11),
        Deco.item("deco_printer.png", 5, 11),
        Deco.item("deco_plant.png", 16, 11),
        Deco.item("deco_printer.png", 21, 11),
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
        for (Deco d : DECOS)
            for (int[] c : d.cells) t[d.y + c[1]][d.x + c[0]] = d.wall ? PARTITION : DECO;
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
            if (x == COL_MID) return Room.SERVER;
            return Room.OFFICE;
        }
        if (x == COL_LEFT) return Room.SECURITY;
        if (x == COL_MID) return Room.WAREHOUSE;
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
        return (r == Room.SECURITY || r == Room.WAREHOUSE) ? BOTTOM_DOOR_Y : TOP_DOOR_Y;
    }

    /** 문 바로 앞 복도 칸의 y. 위쪽 방은 문 아래 줄, 아래쪽 방은 문 위 줄. */
    public static int frontY(Room r) {
        return doorY(r) == TOP_DOOR_Y ? TOP_DOOR_Y + 1 : BOTTOM_DOOR_Y - 1;
    }

    /** 그 칸에 있는 장식 (없으면 null) */
    public static Deco decoAt(int x, int y) {
        for (Deco d : DECOS)
            for (int[] c : d.cells) if (d.x + c[0] == x && d.y + c[1] == y) return d;
        return null;
    }

    /** 화면에 쓰는 한글 방 이름 */
    public static String nameOf(Room r) {
        for (Block b : BLOCKS) if (b.room == r) return b.name;
        return String.valueOf(r);
    }
}
