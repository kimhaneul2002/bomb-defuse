package server;

/**
 * 담당: 공용 (틀은 동건이 2주차에 만든다. 하늘은 자기 명령을 넘기는 줄만 한 줄씩 추가한다.)
 * 접속자 한 명을 담당하는 스레드.
 *
 * TODO(1주차~2주차):
 *  - 소켓에서 한 줄씩 읽는다 (Protocol.parse 로 해석).
 *  - /login 이면 역할을 확인해서 /joined 또는 /error 를 보낸다.
 *  - /chat 이면 모든 접속자에게 "/chat 보낸사람 내용" 으로 중계한다.
 *  - 접속이 끊기면 목록에서 빼고 정리한다.
 */
public class UserService extends Thread {
    // TODO
}
