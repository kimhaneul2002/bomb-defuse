package server;

import common.Constants;
import common.GamePhase;
import common.Protocol;
import common.Role;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 담당: 동건
 * 서버 시작점.
 *
 *  1. ServerSocket(Constants.PORT) 을 열고 accept() 를 반복한다.  (AcceptServer 역할)
 *  2. 접속이 오면 UserService 스레드를 만들어 시작한다.
 *  3. 역할(해체반/전문가)별로 한 명씩 받는다. 같은 역할이 또 오면 거절한다.
 *  4. 두 명이 모두 /ready 를 보내면 /start 를 보내고 TickThread 를 시작한다.
 *  5. broadcast(모두에게), sendTo(역할 한 명에게) 로 메시지를 보낸다.
 *
 * 로직 객체(FieldLogic, MissionLogic, BombLogic)는 여기서 하나씩 만들어
 * UserService 와 TickThread 에 넘긴다.
 */
public class GameServer {
    private final GameState state = new GameState();

    // 로직 객체 (서버에 하나씩)
    // FieldLogic 은 하늘 담당. 생성자에 넘길 값이 생기면 아래 한 줄만 고친다.
    private final FieldLogic fieldLogic = new FieldLogic(this, state);
    private final BombLogic bombLogic = new BombLogic(this, state);
    private final MissionLogic missionLogic = new MissionLogic(this, state, bombLogic);

    /** 로그인한 접속자 (역할 -> 접속자). 아래 synchronized 메서드 안에서만 읽고 쓴다. */
    private final Map<Role, UserService> users = new EnumMap<>(Role.class);
    /** /ready 를 보낸 역할 */
    private final Set<Role> ready = EnumSet.noneOf(Role.class);

    private TickThread tick;

    public static void main(String[] args) {
        new GameServer().run();
    }

    private void run() {
        try (ServerSocket ss = new ServerSocket(Constants.PORT)) {
            log("서버 시작 (포트 " + Constants.PORT + ")");
            while (true) {
                Socket s = ss.accept();
                log("접속: " + s.getRemoteSocketAddress());
                new UserService(s, this, state, fieldLogic, missionLogic, bombLogic).start();
            }
        } catch (IOException e) {
            log("서버 오류: " + e.getMessage());
        }
    }

    // ================= 보내기 =================

    /** 로그인한 모두에게 보낸다. */
    public void broadcast(String msg) {
        List<UserService> list;
        synchronized (this) {
            list = new ArrayList<>(users.values());
        }
        for (UserService u : list) u.send(msg);
    }

    /** 그 역할의 접속자에게만 보낸다. 없으면 무시. */
    public void sendTo(Role role, String msg) {
        UserService u;
        synchronized (this) {
            u = users.get(role);
        }
        if (u != null) u.send(msg);
    }

    // ================= 접속 / 준비 / 종료 =================

    /** 역할 자리를 잡는다. 성공하면 null, 실패하면 거절 이유. */
    public synchronized String login(UserService u, Role role) {
        if (users.containsKey(role)) return "이미 다른 사람이 고른 역할입니다 (" + role + ")";
        if (state.getPhase() == GamePhase.PLAYING) return "이미 게임이 진행 중입니다";
        users.put(role, u);
        u.send(Protocol.make(Protocol.JOINED, role));
        log(u.getNickname() + " 로그인 (" + role + "), 접속 " + users.size() + "/2");
        return null;
    }

    /** 브리핑 준비 완료. 두 역할이 모두 준비되면 게임을 시작한다. (판이 끝난 뒤 다시 하기도 같은 길) */
    public synchronized void ready(Role role) {
        if (state.getPhase() == GamePhase.PLAYING) return;
        ready.add(role);
        log(role + " 준비 완료 (" + ready.size() + "/2)");
        if (ready.size() == Role.values().length && users.size() == Role.values().length) {
            startGame();
        }
    }

    private void startGame() {
        ready.clear();   // 다음 판은 다시 둘 다 /ready
        state.reset();
        state.setPhase(GamePhase.PLAYING);
        log("게임 시작");
        broadcast(Protocol.make(Protocol.START));
        tick = new TickThread(this, state, fieldLogic, bombLogic, missionLogic);
        tick.start();
    }

    /** 접속이 끊긴 접속자를 정리한다. 진행 중이었다면 게임을 멈추고 대기 상태로 돌린다. */
    public synchronized void remove(UserService u) {
        Role role = u.getRole();
        if (role == null || users.get(role) != u) return;   // 로그인 전에 끊긴 경우
        users.remove(role);
        ready.remove(role);
        log(u.getNickname() + " 나감 (" + role + "), 접속 " + users.size() + "/2");
        if (state.getPhase() == GamePhase.PLAYING) {
            stopTick();
            state.reset();
            broadcast(Protocol.make(Protocol.ERROR, "상대가 접속을 끊었습니다. 새 상대를 기다립니다"));
        }
    }

    /**
     * 판이 끝났을 때 (BombLogic 이 /result 를 보낸 뒤). 타이머를 멈춘다.
     * 결과 화면에서 두 사람이 다시 /ready 를 보내면 startGame 이 상태를 새로 만든다.
     */
    public synchronized void endGame() {
        stopTick();
        ready.clear();
    }

    /** 타이머 스레드를 멈춘다. */
    public synchronized void stopTick() {
        if (tick != null) {
            tick.stopTick();
            tick = null;
        }
    }

    static void log(String s) {
        System.out.println("[서버] " + s);
    }
}
