package server;

import common.Constants;
import common.GamePhase;
import common.Protocol;
import common.Protocol.Message;
import common.Role;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;

/**
 * 담당: 공용 (틀은 동건이 11주차에 만든다. 하늘은 자기 명령을 넘기는 줄만 한 줄씩 추가한다.)
 * 접속자 한 명을 담당하는 스레드.
 *
 *  - 소켓에서 한 줄씩 읽는다 (Protocol.parse 로 해석).
 *  - 첫 메시지는 /login 닉네임 역할. 같은 역할이 이미 있으면 /error, 아니면 /joined 역할.
 *  - /chat 이면 모든 접속자에게 "/chat 보낸사람 내용" 으로 중계한다.
 *  - /ready 이면 준비 완료. 둘 다 준비되면 서버가 /start.
 *  - 나머지 명령은 아래 switch 에서 각 로직 객체로 넘긴다.
 *  - 접속이 끊기면 서버 목록에서 빼고 정리한다.
 */
public class UserService extends Thread {
    private final Socket socket;
    private final GameServer server;
    private final GameState state;
    private final FieldLogic field;       // 하늘
    private final MissionLogic mission;   // 동건
    private final BombLogic bomb;         // 동건

    private PrintWriter out;
    private String nickname;
    private Role role;                    // 로그인 전에는 null

    public UserService(Socket socket, GameServer server, GameState state,
                       FieldLogic field, MissionLogic mission, BombLogic bomb) {
        this.socket = socket;
        this.server = server;
        this.state = state;
        this.field = field;
        this.mission = mission;
        this.bomb = bomb;
        setDaemon(true);
    }

    public String getNickname() { return nickname; }
    public Role getRole() { return role; }

    /** 이 접속자에게 한 줄 보낸다. 여러 스레드에서 불러도 섞이지 않게 synchronized. */
    public synchronized void send(String msg) {
        if (out != null) out.println(msg);
    }

    @Override
    public void run() {
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), Constants.CHARSET))) {
            synchronized (this) {
                out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), Constants.CHARSET), true);
            }
            String line;
            while ((line = in.readLine()) != null) {
                Message m = Protocol.parse(line);
                if (m == null) {
                    error("형식이 잘못된 메시지입니다");
                    continue;
                }
                handle(m);
            }
        } catch (IOException e) {
            // 접속 끊김
        } finally {
            server.remove(this);
            try { socket.close(); } catch (IOException ignored) {}
        }
    }

    /** 명령 하나 처리 */
    private void handle(Message m) {
        // 로그인 전에는 /login 만 받는다.
        if (role == null) {
            if (Protocol.LOGIN.equals(m.cmd)) login(m);
            else error("먼저 /login 닉네임 역할 을 보내야 합니다");
            return;
        }

        switch (m.cmd) {
            case Protocol.LOGIN:
                error("이미 로그인했습니다");
                break;
            case Protocol.CHAT:
                if (!m.rest.isEmpty()) server.broadcast(Protocol.make(Protocol.CHAT, nickname, m.rest));
                break;
            case Protocol.READY:
                server.ready(role);
                break;

            // ---- 아래는 게임 진행 중에만 ----
            default:
                if (state.getPhase() != GamePhase.PLAYING) {
                    error("게임이 진행 중이 아닙니다");
                    break;
                }
                handlePlaying(m);
        }
    }

    /** 게임 진행 중 명령. 각자 담당 명령을 한 줄씩 추가한다. */
    private void handlePlaying(Message m) {
        switch (m.cmd) {
            // ---- 하늘 ----
            // case Protocol.MOVE:     field.move(role, m.args()); break;
            // case Protocol.ENTER:    field.enter(role, m.args()); break;
            // case Protocol.EXIT:     field.exit(role); break;
            // case Protocol.CCTV_OFF: field.cctvOff(role, m.args()); break;

            // ---- 동건 ----
            // case Protocol.SUBMIT:   mission.submit(role, m.rest); break;   (12주차)
            // case Protocol.CUT:      bomb.cut(role, m.args()); break;       (12주차)

            default:
                error("알 수 없는 명령입니다: " + m.cmd);
        }
    }

    private void login(Message m) {
        String[] a = m.args();
        if (a.length != 2) {
            error("형식: /login 닉네임 역할 (닉네임에 공백 불가)");
            return;
        }
        Role r;
        try {
            r = Role.valueOf(a[1]);
        } catch (IllegalArgumentException e) {
            error("없는 역할입니다: " + a[1]);
            return;
        }
        nickname = a[0];
        role = r;
        String reason = server.login(this, r);
        if (reason != null) {
            role = null;   // 거절되면 다른 역할로 다시 /login 할 수 있다
            error(reason);
            return;
        }
        // /joined 는 server.login 안에서 보낸다 (다른 메시지보다 먼저 도착하도록)
    }

    private void error(String reason) {
        send(Protocol.make(Protocol.ERROR, reason));
    }
}
