package server;

import common.Constants;
import common.GamePhase;
import common.Protocol;
import common.Role;
import common.WireColor;

/**
 * 담당: 동건
 * 하는 일: 서버실 폭탄: 전문가의 전선 자르기 판정, 성공과 실패 판정(시간 종료, 실수 3번)
 * 주차: 11주차(시간 종료), 12주차(전선 자르기, 실수 3번)
 * 끝나면 /result win 또는 /result lose time|mistake 를 보낸다.
 *
 * 폭탄에는 전선 6개(WireColor 전부)가 있다. 해체반이 모은 색만 자르면 성공.
 * 다른 색을 자르면 실수 +1. 실수는 미니게임 오답과 합쳐서 센다.
 */
public class BombLogic {
    private final GameServer server;
    private final GameState state;
    private final MissionState mission;

    public BombLogic(GameServer server, GameState state) {
        this.server = server;
        this.state = state;
        this.mission = state.getMission();
    }

    /** 남은 시간이 0이 됐을 때 (TickThread 에서 호출). */
    public void timeUp() {
        finish(false, "time");
    }

    /**
     * /cut 색 : 전문가가 전선 하나를 자른다. 전선을 다 모은 뒤에만 된다.
     *  맞는 색: 두 화면에 /cut 색 ok. 모은 색을 다 자르면 /result win.
     *  틀린 색: 두 화면에 /cut 색 bad, /mistake 실수수. 3번이면 /result lose mistake.
     */
    public void cut(Role role, String[] a) {
        if (role != Role.EXPERT) {
            error(role, "전선은 서버실의 전문가만 자를 수 있습니다");
            return;
        }
        if (a.length != 1) {
            error(role, "형식: /cut 색");
            return;
        }
        WireColor c;
        try {
            c = WireColor.valueOf(a[0]);
        } catch (IllegalArgumentException e) {
            error(role, "없는 색입니다: " + a[0]);
            return;
        }
        if (mission.getCollected().size() < Constants.WIRES_TO_COLLECT) {
            error(role, "아직 전선을 다 모으지 못했습니다");
            return;
        }
        // 판정과 기록을 한 번에 (MissionState 안에서 synchronized)
        MissionState.CutResult r = mission.cut(c);
        switch (r) {
            case ALREADY:
                error(role, "이미 자른 전선입니다");
                break;
            case OK:
                GameServer.log("전선 " + c + " 절단 (맞음)");
                server.broadcast(Protocol.make(Protocol.CUT, c, Protocol.OK));
                if (mission.allCut()) finish(true, null);
                break;
            case BAD:
                GameServer.log("전선 " + c + " 절단 (틀림)");
                server.broadcast(Protocol.make(Protocol.CUT, c, Protocol.BAD));
                mistake(mission.addMistake());
                break;
        }
    }

    /** 실수가 늘었을 때 (미니게임 오답, 잘못 자른 전선). 두 화면에 알리고, 3번이면 실패. */
    public void mistake(int n) {
        server.broadcast(Protocol.make(Protocol.MISTAKE, n));
        if (n >= Constants.MAX_MISTAKES) finish(false, "mistake");
    }

    /** 게임을 끝낸다. 진행 중일 때 한 번만 /result 를 보낸다. */
    private void finish(boolean win, String reason) {
        synchronized (state) {
            if (state.getPhase() != GamePhase.PLAYING) return;
            state.setPhase(win ? GamePhase.WIN : GamePhase.LOSE);
        }
        GameServer.log("게임 끝: " + (win ? "성공" : "실패 (" + reason + ")"));
        server.endGame();   // 먼저 정리해야 결과를 받자마자 누른 "다시 도전하기"(/ready)가 지워지지 않는다
        server.broadcast(win ? Protocol.make(Protocol.RESULT, Protocol.WIN)
                             : Protocol.make(Protocol.RESULT, Protocol.LOSE, reason));
    }

    private void error(Role role, String reason) {
        server.sendTo(role, Protocol.make(Protocol.ERROR, reason));
    }
}
