package client;

/**
 * 서버가 보내는 메시지를 계속 읽는 수신 스레드.
 *
 * TODO(클라이언트 담당, 1주차):
 *  - 소켓에서 한 줄씩 읽고 Protocol.parse 로 해석한다.
 *  - /timer, /chat, /joined, /error 를 받으면 화면을 갱신한다.
 *    (Swing 화면은 SwingUtilities.invokeLater 로 갱신할 것)
 */
public class ListenNetwork extends Thread {
    // TODO
}
