package server;

import common.Constants;

/**
 * 담당: 동건
 * 서버 시작점.
 *
 * TODO(1주차~2주차):
 *  1. ServerSocket(Constants.PORT) 을 열고 accept() 를 반복한다.  (AcceptServer 역할)
 *  2. 접속이 오면 UserService 스레드를 만들어 시작한다.
 *  3. 두 명이 모이면 TickThread 를 시작하고 /start 를 보낸다.
 *  4. 접속자 목록을 관리하고, 한 명이 보낸 채팅을 모두에게 중계한다.
 */
public class GameServer {
    public static void main(String[] args) {
        System.out.println("서버 시작 준비 (포트 " + Constants.PORT + ")");
        // TODO
    }
}
