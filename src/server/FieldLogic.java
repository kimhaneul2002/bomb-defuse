package server;

import common.Protocol;
import common.Role;
import common.Room;

/**
 * 담당: 하늘
 * 하는 일: 이동과 벽 충돌, 보안실과 카드키, 문 잠금, 문 앞 CCTV 대기, 들킴과 건물 밖 리스폰
 * 주차: 11주차(이동, 방 입장, 나오기), 12주차(카드키, 문 잠금, 경비, 들킴), 13주차(CCTV)
 * 화면 전환: 방에 들어가면 두 클라이언트에 /enter 방, 나오면 /exit 방 을 보낸다 (보안실 포함).
 * 동건 쪽을 부르는 곳: 방 입장은 MissionLogic.startRoom(방), 들킴은 MissionState.reset()
 *
 * 판정은 서버만 한다. 클라이언트가 /move 를 보내도 여기서 통과해야 /pos 가 나간다.
 */
public class FieldLogic {
    private final GameServer server;
    private final GameState state;
    private final FieldState field;

    public FieldLogic(GameServer server, GameState state) {
        this.server = server;
        this.state = state;
        this.field = state.getField();
    }

    /** 게임 시작 때 지금 상태를 두 화면에 보낸다. (TickThread 시작할 때 부름) */
    public void sendStart() {
        sendLocked();
        sendGuard();
        sendPos();
    }

    /** /move x y : 해체반이 옆 칸으로 이동 */
    public void move(Role role, String[] a) {
        if (role != Role.DEFUSER || a.length != 2) return;
        int nx, ny;
        try {
            nx = Integer.parseInt(a[0]);
            ny = Integer.parseInt(a[1]);
        } catch (NumberFormatException e) {
            return;
        }
        if (!field.tryMove(nx, ny)) return;   // 벽이나 먼 칸이면 무시 (화면은 서버가 보낸 /pos 대로만 움직인다)
        sendPos();
        // 해체반이 스스로 손전등 안으로 들어간 경우. tick 에서만 보면 0.5초 사이에 지나가 버린다.
        checkCaught("move");
    }

    /** /enter 방 : 문 위에서 방에 들어간다 */
    public void enter(Role role, String[] a, MissionLogic mission) {
        if (role != Role.DEFUSER || a.length != 1) return;
        Room r;
        try {
            r = Room.valueOf(a[0]);
        } catch (IllegalArgumentException e) {
            error(role, "없는 방입니다: " + a[0]);
            return;
        }
        if (r == Room.SERVER) {
            error(role, "서버실은 해체반이 들어갈 수 없습니다");
            return;
        }
        if (r != Room.SECURITY && !field.hasCardKey()) {
            error(role, "잠겨 있습니다. 보안실에서 카드키를 먼저 얻으세요");
            return;
        }
        // 13주차: 문 앞 CCTV가 켜져 있으면 들킴
        boolean hadKey = field.hasCardKey();
        if (!field.enter(r)) {
            error(role, "문 앞에서만 들어갈 수 있습니다");
            return;
        }
        server.broadcast(Protocol.make(Protocol.ENTER, r));
        if (r == Room.SECURITY) {
            if (!hadKey) {
                GameServer.log("카드키 획득 → 방 잠금 해제");
                sendLocked();   // /locked off
            }
        } else {
            mission.startRoom(r);
        }
    }

    /** /exit : 방에서 나와 그 방 문 위에 선다 */
    public void exit(Role role) {
        if (role != Role.DEFUSER) return;
        Room r = field.exit();
        if (r == null) return;
        // 13주차: 문 앞 CCTV가 켜져 있으면 /blocked
        server.broadcast(Protocol.make(Protocol.EXIT, r));
        sendPos();
    }

    /** 0.5초마다 (TickThread). 경비를 움직이고, 경비가 해체반 쪽으로 온 경우를 판정한다. */
    public void tick() {
        field.moveGuard();
        sendGuard();
        checkCaught("tick");
    }

    /**
     * 들킴 판정. 이동(move)과 경비(tick) 두 곳에서 부른다.
     * 들키면 해체반은 건물 밖으로, 카드키와 문 잠금, 미션 진행을 처음으로. 시간과 실수는 그대로.
     */
    private void checkCaught(String where) {
        int[] at = field.catchIfInRange();
        if (at == null) return;
        GameServer.log("들킴: 해체반 (" + at[0] + "," + at[1] + "), 경비 ("
                + at[2] + "," + at[3] + ") 판정 위치: " + where);
        state.getMission().reset();   // 동건: 미션, 전선, 정답 초기화
        server.broadcast(Protocol.make(Protocol.CAUGHT));
        sendLocked();
        sendGuard();
        sendPos();
    }

    private void sendPos() {
        server.broadcast(Protocol.make(Protocol.POS, field.getX(), field.getY()));
    }

    /** /guard x y 방향(1 오른쪽, -1 왼쪽) */
    private void sendGuard() {
        int[] g = field.getGuard();
        server.broadcast(Protocol.make(Protocol.GUARD, g[0], g[1], g[2]));
    }

    /** /locked on|off : 카드키가 없으면 on */
    private void sendLocked() {
        server.broadcast(Protocol.make(Protocol.LOCKED, field.hasCardKey() ? Protocol.OFF : Protocol.ON));
    }

    private void error(Role role, String reason) {
        server.sendTo(role, Protocol.make(Protocol.ERROR, reason));
    }
}
