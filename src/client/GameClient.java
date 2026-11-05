package client;

import common.Constants;

/**
 * 클라이언트 시작점. 같은 코드로 해체반/전문가 화면을 모두 보여 준다.
 *
 * TODO(클라이언트 담당, 1주차):
 *  1. 접속 화면: 서버 주소(기본 Constants.DEFAULT_HOST), 닉네임, 역할 선택.
 *  2. 서버에 연결하고 /login 을 보낸다.
 *  3. ListenNetwork 스레드를 시작해서 서버 메시지를 받는다.
 *  4. 채팅 입력과 남은 시간 표시.
 */
public class GameClient {
    public static void main(String[] args) {
        System.out.println("클라이언트 시작 준비 (" + Constants.DEFAULT_HOST + ":" + Constants.PORT + ")");
        // TODO
    }
}
