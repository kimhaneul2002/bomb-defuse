package server;

import common.Constants;
import common.GamePhase;

/**
 * 게임 공유 상태.
 * UserService 스레드(접속자마다)와 TickThread 가 함께 읽고 쓰므로
 * 값을 바꾸고 읽는 메서드는 모두 synchronized 로 보호한다.
 *
 * 담당: 공용 (틀은 동건. FieldState는 하늘, MissionState는 동건이 각자 채운다.)
 *
 * TODO: 아래 필드와 메서드를 채워 나간다.
 */
public class GameState {
    private GamePhase phase = GamePhase.WAITING;
    private int timeLeft = Constants.TIME_LIMIT_SEC;
    private int mistakes = 0;

    // TODO 2주차: 해체반 위치(x, y)
    // TODO 3주차: 클리어한 방, 모은 전선 색, 미니게임 정답
    // TODO 4주차: 경비 위치, 카드키 여부, 문 잠금
    // TODO 5주차: CCTV 상태와 쿨타임

    public synchronized GamePhase getPhase() { return phase; }
    public synchronized void setPhase(GamePhase p) { phase = p; }
    public synchronized int getTimeLeft() { return timeLeft; }
    public synchronized int getMistakes() { return mistakes; }

    // TODO 1주차: 1초에 한 번 timeLeft 를 줄이는 메서드 (TickThread 에서 호출)
}
