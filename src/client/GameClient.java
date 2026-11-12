package client;

import common.Constants;

/**
 * 클라이언트 시작점. 같은 코드로 해체반/전문가 화면을 모두 보여 준다.
 *
 * 담당: 동건 (접속 화면, 메인 창, 화면 전환)
 * 창 크기와 색은 UiStyle, docs/UI_LAYOUT.md 를 따른다.
 *
 * TODO(11주차):
 *  1. 접속 화면: 서버 주소(기본 Constants.DEFAULT_HOST), 닉네임, 역할 선택.
 *  2. 서버에 연결하고 /login 을 보낸다.
 *  3. ListenNetwork 스레드를 시작해서 서버 메시지를 받는다.
 *  4. 메인 창: 제목줄(TopBar), 상태 줄(StatusBar), 채팅(ChatPanel)은 고정.
 *     가운데 840x430은 CardLayout으로 바꾼다: 복도 HallPanel, 보안실 SecurityPanel (하늘)
 *     / 방 화면, 폭탄, 전문가 ExpertPanel, 결과 ResultPanel (동건).
 */
public class GameClient {
    public static void main(String[] args) {
        System.out.println("클라이언트 시작 준비 (" + Constants.DEFAULT_HOST + ":" + Constants.PORT + ")");
        // TODO
    }
}
