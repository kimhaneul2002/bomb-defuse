package common;

/**
 * 서버와 클라이언트가 주고받는 메시지 규약.
 *
 * 형식:  한 줄에 메시지 하나,  "/명령 값1 값2 ..."  (공백 한 칸으로 구분)
 *  - 채팅처럼 내용에 공백이 들어가는 메시지는 마지막 값 전체를 내용으로 읽는다. (Message.rest)
 *  - 자세한 표는 docs/PROTOCOL.md
 *
 * 규칙: 명령 이름 문자열은 이 파일에서만 정의하고, 서버와 클라이언트는 상수로만 쓴다.
 *       새 명령을 추가하면 docs/PROTOCOL.md도 같이 고친다.
 */
public final class Protocol {
    private Protocol() {}

    // ================= 클라이언트 -> 서버 =================
    public static final String LOGIN      = "/login";     // 닉네임 역할            [1주차]
    public static final String CHAT       = "/chat";      // 내용                   [1주차]
    public static final String READY      = "/ready";     //                        [2주차] 브리핑 준비 완료
    public static final String MOVE       = "/move";      // x y                    [2주차]
    public static final String ENTER      = "/enter";     // 방이름(Room)           [2주차]
    public static final String EXIT       = "/exit";      //                        [2주차]
    public static final String SUBMIT     = "/submit";    // 답                     [3주차]
    public static final String CCTV_OFF   = "/cctvoff";   // CCTV번호(1~2)          [13주차] 전문가가 CCTV 끄기
    public static final String CUT        = "/cut";       // 색(WireColor)          [3주차]

    // ================= 서버 -> 클라이언트 =================
    public static final String JOINED     = "/joined";    // 역할(Role)             [1주차] 접속 성공
    public static final String ERROR      = "/error";     // 이유(내용)             [1주차] 거절·오류
    public static final String START      = "/start";     //                        [1주차] 게임 시작
    public static final String TIMER      = "/timer";     // 남은초                 [1주차]
    public static final String POS        = "/pos";       // x y                    [2주차] 해체반 위치
    public static final String LOCKED     = "/locked";    // on|off                 [12주차] 방 문 잠금
    public static final String GUARD      = "/guard";     // x y 방향(1|-1)         [12주차] 경비 위치, 바라보는 쪽
    public static final String CAUGHT     = "/caught";    // guard | cctv 번호      [12~13주차] 들켜서 초기화, 원인
    public static final String CLEAR      = "/clear";     // 방이름 색              [3주차] 미션 클리어
    public static final String MISTAKE    = "/mistake";   // 현재 실수 수           [3주차]
    public static final String CCTV       = "/cctv";      // 번호 방 on|off 꺼진남은초 재사용남은초 [13주차] (전문가에게)
    public static final String BLOCKED    = "/blocked";   // 번호 | off             [13주차] 방에서 나왔는데 문 앞 CCTV가 켜져 있어 대기
    public static final String RESULT     = "/result";    // win|lose 이유          [3주차]
    public static final String PUZZLE     = "/puzzle";    // 방 값...               [12주차] 미니게임 문제 (해체반에게)
    public static final String MANUAL     = "/manual";    // 방 값...               [12주차] 미니게임 매뉴얼 (전문가에게)
    // 채팅 중계는 서버 -> 클라이언트도 CHAT 을 쓴다:  "/chat 보낸사람 내용"
    // 화면 전환은 서버 -> 클라이언트도 ENTER, EXIT 을 쓴다:  "/enter 방", "/exit 방"  [11주차]
    // 전선 자르기 결과는 서버 -> 클라이언트도 CUT 을 쓴다:  "/cut 색 ok|bad"  [12주차]

    // ================= 값 =================
    public static final String ON = "on";
    public static final String OFF = "off";
    public static final String GUARD_CAUSE = "guard";   // /caught guard  [13주차]
    public static final String CCTV_CAUSE = "cctv";     // /caught cctv 1 [13주차]
    public static final String WIN = "win";
    public static final String LOSE = "lose";
    public static final String OK = "ok";     // /cut 색 ok  : 맞는 전선을 잘랐다   [12주차]
    public static final String BAD = "bad";   // /cut 색 bad : 다른 색을 잘랐다     [12주차]
    /** 로비 금고 기호 6개. /puzzle, /manual 에 이 이름 그대로 쓴다. [12주차] */
    public static final String[] LOBBY_SYMBOLS = {"TRIANGLE", "CIRCLE", "SQUARE", "DIAMOND", "STAR", "PLUS"};
    /** 창고 모스 신호: 짧게(.)와 길게(-). 글자 하나의 신호는 ".-" 처럼 이어 쓴다. [13주차] */
    public static final char DOT = '.';
    public static final char DASH = '-';
    /** 사무실 회로 스위치 5개. /submit A 처럼 한 번 누를 때마다 보낸다. [13주차] */
    public static final String[] OFFICE_SWITCHES = {"A", "B", "C", "D", "E"};

    // ================= 메시지 만들기 / 읽기 =================

    /** make("/move", 10, 5) -> "/move 10 5" */
    public static String make(String cmd, Object... args) {
        StringBuilder sb = new StringBuilder(cmd);
        for (Object a : args) sb.append(' ').append(a);
        return sb.toString();
    }

    /** 한 줄을 읽어서 Message 로 바꾼다. 형식이 틀리면 null. */
    public static Message parse(String line) {
        if (line == null) return null;
        line = line.trim();
        if (line.isEmpty() || line.charAt(0) != '/') return null;
        int sp = line.indexOf(' ');
        if (sp < 0) return new Message(line, "");
        return new Message(line.substring(0, sp), line.substring(sp + 1).trim());
    }

    /** 읽은 메시지. cmd 는 "/move", rest 는 명령 뒤의 나머지 전체. */
    public static final class Message {
        public final String cmd;
        public final String rest;

        public Message(String cmd, String rest) {
            this.cmd = cmd;
            this.rest = rest;
        }

        /** 공백으로 나눈 값들. "/move 10 5" -> ["10", "5"] */
        public String[] args() {
            return rest.isEmpty() ? new String[0] : rest.split(" ");
        }

        /** 앞의 값 하나를 떼고 나머지 반환. "/chat 하늘 안녕 하세요" -> first="하늘", rest="안녕 하세요" */
        public String first() {
            int sp = rest.indexOf(' ');
            return sp < 0 ? rest : rest.substring(0, sp);
        }

        public String afterFirst() {
            int sp = rest.indexOf(' ');
            return sp < 0 ? "" : rest.substring(sp + 1);
        }

        @Override
        public String toString() {
            return cmd + (rest.isEmpty() ? "" : " " + rest);
        }
    }
}
