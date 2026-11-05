import common.Protocol;
import common.Protocol.Message;

/** Protocol 이 의도대로 만들고 읽는지 확인하는 간단한 점검 프로그램. */
public class ProtocolCheck {
    static int fail = 0;

    static void check(boolean ok, String name) {
        System.out.println((ok ? "OK   " : "FAIL ") + name);
        if (!ok) fail++;
    }

    public static void main(String[] args) {
        check(Protocol.make(Protocol.MOVE, 10, 5).equals("/move 10 5"), "make /move 10 5");

        Message m = Protocol.parse("/move 10 5");
        check(m != null && m.cmd.equals("/move") && m.args().length == 2 && m.args()[1].equals("5"), "parse /move 10 5");

        Message c = Protocol.parse("/chat 하늘 안녕 하세요");
        check(c != null && c.first().equals("하늘") && c.afterFirst().equals("안녕 하세요"), "parse chat with spaces");

        Message t = Protocol.parse("/start");
        check(t != null && t.cmd.equals("/start") && t.args().length == 0, "parse command without args");

        check(Protocol.parse("안녕") == null, "reject line without slash");
        check(Protocol.parse("") == null && Protocol.parse(null) == null, "reject empty and null");

        System.out.println(fail == 0 ? "전부 통과" : fail + "개 실패");
        System.exit(fail == 0 ? 0 : 1);
    }
}
