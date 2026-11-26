package client;

import common.Protocol;
import common.Protocol.Message;
import common.MapData;
import common.Role;
import common.Room;
import common.WireColor;

import javax.swing.SwingUtilities;
import java.io.BufferedReader;
import java.io.IOException;

/**
 * 서버가 보내는 메시지를 계속 읽는 수신 스레드.
 *
 * 담당: 공용 (틀은 동건이 11주차에 만든다. 하늘은 /pos, /guard 등 자기 명령을 넘기는 줄만 한 줄씩 추가한다.)
 *
 *  - 소켓에서 한 줄씩 읽고 Protocol.parse 로 해석한다.
 *  - Swing 화면은 SwingUtilities.invokeLater 로 갱신한다 (handle 은 항상 EDT 에서 돈다).
 */
public class ListenNetwork extends Thread {
    private final BufferedReader in;
    private final GameClient client;

    public ListenNetwork(BufferedReader in, GameClient client) {
        super("ListenNetwork");
        this.in = in;
        this.client = client;
        setDaemon(true);
    }

    @Override
    public void run() {
        try {
            String line;
            while ((line = in.readLine()) != null) {
                Message m = Protocol.parse(line);
                if (m == null) continue;
                SwingUtilities.invokeLater(() -> handle(m));
            }
        } catch (IOException e) {
            // 연결 끊김
        }
        SwingUtilities.invokeLater(client::onDisconnected);
    }

    /** EDT 에서 실행된다. 명령마다 화면 쪽 메서드를 부른다. */
    private void handle(Message m) {
        try {
            switch (m.cmd) {
                // ---- 동건 ----
                case Protocol.JOINED: client.onJoined(Role.valueOf(m.rest)); break;
                case Protocol.ERROR:  client.onError(m.rest); break;
                case Protocol.START:  client.onStart(); break;
                case Protocol.TIMER:  client.onTimer(Integer.parseInt(m.rest)); break;
                case Protocol.CHAT:   client.onChat(m.first(), m.afterFirst()); break;
                case Protocol.RESULT: client.onResult(m.first(), m.afterFirst()); break;
                case Protocol.PUZZLE: client.onPuzzle(m.args()); break;
                case Protocol.MANUAL: client.onManual(m.args()); break;
                case Protocol.CLEAR:  client.onClear(Room.valueOf(m.args()[0]), WireColor.valueOf(m.args()[1])); break;
                case Protocol.MISTAKE: client.onMistake(Integer.parseInt(m.rest)); break;
                case Protocol.CUT:    client.onCut(WireColor.valueOf(m.args()[0]), Protocol.OK.equals(m.args()[1])); break;

                // ---- 하늘 ----
                case Protocol.POS:    onPos(Integer.parseInt(m.args()[0]), Integer.parseInt(m.args()[1])); break;
                case Protocol.ENTER:  onEnter(Room.valueOf(m.rest)); break;
                case Protocol.EXIT:   onExit(Room.valueOf(m.rest)); break;
                case Protocol.LOCKED: onLocked(Protocol.ON.equals(m.rest)); break;
                case Protocol.GUARD:  onGuard(m.args()); break;
                case Protocol.CAUGHT: onCaught(m.args()); break;
                case Protocol.CCTV:   onCctv(m.args()); break;
                case Protocol.BLOCKED: onBlocked(m.rest); break;

                default:
                    System.out.println("[클라이언트] 처리하지 않는 메시지: " + m);
            }
        } catch (RuntimeException e) {
            System.out.println("[클라이언트] 메시지 처리 오류: " + m + " (" + e + ")");
        }
    }

    // ================= 하늘: 복도 화면 =================

    /** 복도 화면. 보낼 통로와 채팅 연결도 같이 넣어 준다 (HallPanel 생성자는 역할만 받기 때문). */
    private HallPanel hall() {
        HallPanel h = client.getHallPanel();
        h.setSender(client::send);
        h.setChatFocus(client.getChatPanel()::focusInput);
        client.getChatPanel().setAfterSend(h::requestFocusInWindow);
        return h;
    }

    private void onPos(int x, int y) {
        HallPanel h = hall();
        h.setDefuser(x, y);
        if (h.getRoom() != null) return;
        // 제목줄 위치: 전문가는 항상 서버실, 해체반은 서 있는 곳
        if (client.getRole() == Role.EXPERT) client.getTopBar().setPlace("서버실");
        else client.getTopBar().setPlace(MapData.tile(x, y) == MapData.OUTSIDE ? "건물 밖" : "복도");
    }

    private void onEnter(Room r) {
        hall().setRoom(r);
        if (client.getRole() == Role.DEFUSER) client.getTopBar().setPlace(MapData.nameOf(r));
        client.getChatPanel().appendSystem("해체반이 " + MapData.nameOf(r) + "에 들어갔습니다.");
    }

    private void onExit(Room r) {
        hall().setRoom(null);   // 위치 표시는 뒤따라 오는 /pos 가 고친다
        client.onRoomExit();    // 동건: 방 화면 -> 복도 화면
        client.getChatPanel().appendSystem("해체반이 " + MapData.nameOf(r) + "에서 나왔습니다.");
    }

    private void onLocked(boolean on) {
        hall().setLocked(on);
        client.getStatusBar().setCardKey(!on);   // 카드키가 있으면 잠금 off
    }

    private void onGuard(String[] a) {
        hall().setGuard(Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2]));
    }

    /** /cctv 번호 방 on|off 꺼진남은초 재사용남은초 (전문가만 받는다) */
    private void onCctv(String[] a) {
        hall().setCctv(Integer.parseInt(a[0]), Room.valueOf(a[1]), Protocol.ON.equals(a[2]),
                Integer.parseInt(a[3]), Integer.parseInt(a[4]));
    }

    /** /blocked 번호 | off : 방에서 나왔는데 문 앞 CCTV가 켜져 있어 대기 */
    private void onBlocked(String v) {
        boolean off = Protocol.OFF.equals(v);
        hall().setBlocked(off ? 0 : Integer.parseInt(v));
        if (off) {
            client.getChatPanel().appendSystem("CCTV가 꺼졌습니다. 5초 안에 문 앞을 벗어나세요.");
        } else {
            client.getChatPanel().appendSystem(client.getRole() == Role.DEFUSER
                    ? "문 앞 CCTV " + v + "이(가) 켜져 있어 움직일 수 없습니다. 전문가에게 꺼 달라고 하세요."
                    : "해체반이 CCTV " + v + " 앞에서 기다립니다. CCTV " + v + "을(를) 꺼 주세요.");
        }
    }

    private void onCaught(String[] a) {
        String cause = a.length >= 2 && Protocol.CCTV_CAUSE.equals(a[0]) ? "CCTV " + a[1] : "경비";
        hall().showCaught(cause);
        client.onRoomExit();    // 동건: 방 화면이었으면 복도 화면으로
        client.clearWires();    // 동건: 모은 전선 비우기
        // 들키면 카드키, 방, 전선은 처음으로 (실수는 그대로)
        StatusBar sb = client.getStatusBar();
        sb.setCardKey(false);
        for (Room r : new Room[]{Room.LOBBY, Room.WAREHOUSE, Room.OFFICE}) sb.setRoomCleared(r, false);
        sb.setWires(0);
        client.getChatPanel().appendSystem(client.getRole() == Role.DEFUSER
                ? cause + "에 들켰습니다. 건물 밖으로 돌아갑니다. 카드키부터 다시 얻으세요."
                : "해체반이 " + cause + "에 들켰습니다. 진행이 초기화되고 CCTV 위치가 바뀝니다.");
    }
}
