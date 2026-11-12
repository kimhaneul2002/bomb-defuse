package client;

/**
 * 서버가 보내는 메시지를 계속 읽는 수신 스레드.
 *
 * 담당: 공용 (틀은 동건이 11주차에 만든다. 하늘은 /pos, /guard 등 자기 명령을 넘기는 줄만 한 줄씩 추가한다.)
 *
 * TODO(11주차):
 *  - 소켓에서 한 줄씩 읽고 Protocol.parse 로 해석한다.
 *  - /timer, /chat, /joined, /error 를 받으면 화면을 갱신한다.
 *    (Swing 화면은 SwingUtilities.invokeLater 로 갱신할 것)
 */
public class ListenNetwork extends Thread {
    // TODO
}
