package server;

import common.GamePhase;
import common.Protocol;

/**
 * 담당: 동건
 * 하는 일: 서버실 폭탄: 전문가의 전선 자르기 판정, 성공과 실패 판정(시간 종료, 실수 3번)
 * 주차: 11주차(시간 종료), 12주차(전선 자르기, 실수 3번)
 * 끝나면 /result win 또는 /result lose time|mistake 를 보낸다.
 */
public class BombLogic {
    private final GameServer server;
    private final GameState state;

    public BombLogic(GameServer server, GameState state) {
        this.server = server;
        this.state = state;
    }

    /** 남은 시간이 0이 됐을 때 (TickThread 에서 호출). */
    public void timeUp() {
        synchronized (state) {
            if (state.getPhase() != GamePhase.PLAYING) return;
            state.setPhase(GamePhase.LOSE);
        }
        server.broadcast(Protocol.make(Protocol.RESULT, Protocol.LOSE, "time"));
        server.stopTick();
    }

    // TODO 12주차: cut(WireColor) - 전선 자르기 판정, 실수 3번이면 /result lose mistake
}
