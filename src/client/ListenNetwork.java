package client;

import common.Protocol;
import common.Protocol.Message;
import common.Role;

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
                // 12주차~: /clear, /mistake

                // ---- 하늘 ----
                // case Protocol.POS:    client.getHallPanel().setDefuser(...); break;
                // case Protocol.ENTER:  ... ; break;
                // case Protocol.EXIT:   ... ; break;
                // case Protocol.GUARD:  ... ; break;
                // case Protocol.LOCKED: ... ; break;

                default:
                    System.out.println("[클라이언트] 처리하지 않는 메시지: " + m);
            }
        } catch (RuntimeException e) {
            System.out.println("[클라이언트] 메시지 처리 오류: " + m + " (" + e + ")");
        }
    }
}
