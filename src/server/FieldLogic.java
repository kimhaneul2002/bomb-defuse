package server;

import common.Protocol;
import common.Role;
import common.Room;

/**
 * 담당: 하늘
 * 하는 일: 이동과 벽 충돌, 보안실과 카드키, 문 잠금, 문 앞 CCTV 대기, 들킴과 건물 밖 리스폰
 * 주차: 11~13주차 (11주차: 이동, 방 입장, 방 나오기)
 * 화면 전환: 방에 들어가면 두 클라이언트에 /enter 방, 나오면 /exit 방 을 보낸다 (보안실 포함).
 * 동건 쪽을 부르는 곳: 방 입장은 MissionLogic.startRoom(방), 들킴은 MissionState.reset()
 *
 * 판정은 서버만 한다. 클라이언트가 /move 를 보내도 여기서 통과해야 /pos 가 나간다.
 */
public class FieldLogic {
    private final GameServer server;
    private final FieldState field;

    public FieldLogic(GameServer server, GameState state) {
        this.server = server;
        this.field = state.getField();
    }

    /** 게임 시작 때 지금 위치를 두 화면에 보낸다. (TickThread 시작할 때 부름) */
    public void sendStart() {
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
        if (field.tryMove(nx, ny)) sendPos();
        // 벽이나 먼 칸이면 무시 (화면은 서버가 보낸 /pos 대로만 움직인다)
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
        // 12주차: 카드키가 없으면 보안실 말고는 잠겨 있다 (/locked)
        // 13주차: 문 앞 CCTV가 켜져 있으면 들킴
        if (!field.enter(r)) {
            error(role, "문 앞에서만 들어갈 수 있습니다");
            return;
        }
        server.broadcast(Protocol.make(Protocol.ENTER, r));
        if (r != Room.SECURITY) mission.startRoom(r);   // 보안실은 하늘이 처리 (12주차)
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

    private void sendPos() {
        server.broadcast(Protocol.make(Protocol.POS, field.getX(), field.getY()));
    }

    private void error(Role role, String reason) {
        server.sendTo(role, Protocol.make(Protocol.ERROR, reason));
    }
}
