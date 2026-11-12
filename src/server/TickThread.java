package server;

/**
 * Constants.TICK_MS(0.5초)마다 게임 상태를 갱신하고 클라이언트들에 보내는 스레드.
 *
 * 담당: 공용 (타이머는 동건, 경비와 CCTV 호출은 하늘이 한 줄씩 추가)
 *
 * TODO:
 *  동건 11주차: 타이머를 줄이고 /timer 를 보낸다. 0이 되면 실패 처리.
 *  하늘 12주차: 경비를 이동시키고 /guard 를 보낸다. 들킴 판정.
 *  하늘 13주차: CCTV 끄기 시간과 쿨타임을 갱신한다.
 */
public class TickThread extends Thread {
    // TODO
}
