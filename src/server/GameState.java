package server;

import common.Constants;
import common.GamePhase;

/**
 * 게임 공유 상태.
 * UserService 스레드(접속자마다)와 TickThread 가 함께 읽고 쓰므로
 * 값을 바꾸고 읽는 메서드는 모두 synchronized 로 보호한다.
 *
 * 담당: 공용 (틀은 동건. FieldState는 하늘, MissionState는 동건이 각자 채운다.)
 *  - 여기에는 진행 상태(phase)와 남은 시간만 둔다.
 *  - 해체반 위치, 경비, 카드키, 문, CCTV  -> FieldState (하늘)
 *  - 방 문제와 정답, 전선, 실수 횟수        -> MissionState (동건)
 */
public class GameState {
    private GamePhase phase = GamePhase.WAITING;
    private int timeLeft = Constants.TIME_LIMIT_SEC;

    private final FieldState field = new FieldState();
    private final MissionState mission = new MissionState();

    public synchronized GamePhase getPhase() { return phase; }
    public synchronized void setPhase(GamePhase p) { phase = p; }
    public synchronized int getTimeLeft() { return timeLeft; }

    public FieldState getField() { return field; }
    public MissionState getMission() { return mission; }

    /** 1초 지남. 진행 중일 때만 줄인다. 줄인 뒤 남은 초를 돌려준다. (TickThread 에서 호출) */
    public synchronized int tickSecond() {
        if (phase == GamePhase.PLAYING && timeLeft > 0) timeLeft--;
        return timeLeft;
    }

    /** 새 게임을 위해 대기 상태와 처음 시간으로 돌린다. */
    public synchronized void reset() {
        phase = GamePhase.WAITING;
        timeLeft = Constants.TIME_LIMIT_SEC;
        field.reset();   // 하늘: 해체반을 건물 밖 시작 지점으로
        mission.newGame();   // 동건: 방별 전선 색, 문제 새로
    }
}
