package server;

import common.Constants;
import common.GamePhase;
import common.Protocol;

/**
 * Constants.TICK_MS(0.5초)마다 게임 상태를 갱신하고 클라이언트들에 보내는 스레드.
 *
 * 담당: 공용 (타이머는 동건, 경비와 CCTV 호출은 하늘이 한 줄씩 추가)
 *
 *  동건 11주차: 1초마다 타이머를 줄이고 /timer 를 보낸다. 0이 되면 BombLogic.timeUp().
 *  하늘 12주차: 경비를 이동시키고 /guard 를 보낸다. 들킴 판정.  (아래 "하늘" 자리)
 *  하늘 13주차: CCTV 끄기 시간과 쿨타임을 갱신한다.
 *  동건 13주차: 1초마다 사무실 회로 제한 시간을 줄인다 (MissionLogic.tickSecond).
 */
public class TickThread extends Thread {
    private final GameServer server;
    private final GameState state;
    private final FieldLogic field;
    private final BombLogic bomb;
    private final MissionLogic mission;
    private volatile boolean running = true;

    public TickThread(GameServer server, GameState state, FieldLogic field, BombLogic bomb, MissionLogic mission) {
        super("TickThread");
        this.server = server;
        this.state = state;
        this.field = field;
        this.bomb = bomb;
        this.mission = mission;
        setDaemon(true);
    }

    /** 스레드를 멈춘다. 다른 스레드에서 불러도 된다. */
    public void stopTick() {
        running = false;
        interrupt();
    }

    @Override
    public void run() {
        final int ticksPerSec = 1000 / Constants.TICK_MS;
        int tickCount = 0;
        server.broadcast(Protocol.make(Protocol.TIMER, state.getTimeLeft()));
        field.sendStart();   // 하늘: 시작 위치 /pos

        while (running && state.getPhase() == GamePhase.PLAYING) {
            try {
                Thread.sleep(Constants.TICK_MS);
            } catch (InterruptedException e) {
                break;
            }
            if (!running) break;
            tickCount++;

            // ---- 하늘: 0.5초마다 (경비 이동, 들킴 판정, CCTV) ----
            field.tick();

            // ---- 동건: 1초마다 타이머 ----
            if (tickCount % ticksPerSec == 0) {
                int left = state.tickSecond();
                server.broadcast(Protocol.make(Protocol.TIMER, left));
                if (left <= 0) {
                    bomb.timeUp();
                    break;
                }
                mission.tickSecond();   // 사무실 회로 제한 시간
            }
        }
    }
}
