package client;

import common.Constants;
import common.Protocol;
import common.Role;
import common.Room;
import common.WireColor;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;

/**
 * 클라이언트 시작점. 같은 코드로 해체반/전문가 화면을 모두 보여 준다.
 *
 * 담당: 동건 (접속 화면, 메인 창, 화면 전환)
 * 창 크기와 색은 UiStyle, docs/UI_LAYOUT.md 를 따른다.
 *
 *  1. 접속 화면: 서버 주소(기본 Constants.DEFAULT_HOST), 닉네임, 역할 선택.
 *  2. 서버에 연결하고 /login 을 보낸다. /error 가 오면 다른 역할로 다시 시도할 수 있다.
 *  3. ListenNetwork 스레드를 시작해서 서버 메시지를 받는다.
 *  4. /joined 가 오면 메인 창: 제목줄(TopBar), 상태 줄(StatusBar), 채팅(ChatPanel)은 고정.
 *     가운데 792x430(UiStyle.CENTER_W)은 CardLayout으로 바꾼다 (showCard). 처음은 브리핑(준비 완료 버튼 -> /ready).
 *     /start 가 오면 복도 카드(HallPanel)로 바꾼다.
 *     카드: 복도 HallPanel, 보안실 SecurityPanel (하늘) / 방 화면, 폭탄, 전문가 ExpertPanel, 결과 ResultPanel (동건).
 */
public class GameClient {
    // ---- 가운데 카드 이름 ----
    public static final String CARD_BRIEFING = "BRIEFING";
    public static final String CARD_HALL = "HALL";
    public static final String CARD_LOBBY = "LOBBY";      // 12주차: 로비 금고 (해체반 문제 / 전문가 매뉴얼)
    public static final String CARD_WAREHOUSE = "WAREHOUSE";   // 13주차: 창고 모스
    public static final String CARD_OFFICE = "OFFICE";         // 13주차: 사무실 회로
    public static final String CARD_RESULT = "RESULT";    // 12주차: 성공·실패
    public static final String CARD_LOST = "LOST";        // 13주차: 연결 끊김 (다시 연결 / 접속 화면으로)

    private Socket socket;
    private PrintWriter out;
    private Role role;
    private String nickname;

    // 접속 화면
    private JFrame loginFrame;
    private JTextField hostField;
    private JTextField portField;
    private JTextField nickField;
    private JButton connectBtn;
    private JLabel connectState;
    private JButton loginBtn;
    private JLabel roleState;
    private Role chosenRole = Role.DEFUSER;
    private JPanel defuserCard, expertCard;
    private JButton defuserPick, expertPick;
    /** 마지막으로 연결한 서버 (연결 끊김 화면, 다시 연결에 쓴다) */
    private String serverHost = Constants.DEFAULT_HOST;
    private int serverPort = Constants.PORT;
    /** "다시 연결"로 /login 을 보낸 뒤 /joined 를 기다리는 중 */
    private boolean reconnecting;
    private JLabel lostServer, lostState;
    private JButton lostRetry;
    private static final Color CELL = new Color(0x22364C);

    // 메인 창
    private JFrame mainFrame;
    private TopBar topBar;
    private StatusBar statusBar;
    private ChatPanel chatPanel;
    private JPanel center;
    private CardLayout cards;
    private HallPanel hallPanel;
    private LobbyGame lobbyGame;
    private WarehouseGame warehouseGame;
    private OfficeGame officeGame;
    /** 해체반이 지금 풀고 있는 방 (/puzzle 로 정하고, 방에서 나오면 null) */
    private Room puzzleRoom;
    private ExpertPanel expertPanel;   // 전문가만: 탭 "매뉴얼 | 관제 | 폭탄"
    private ResultPanel resultPanel;
    // 결과 화면에 쓸 값 (서버가 보낸 것만 기록)
    private int timeLeft = Constants.TIME_LIMIT_SEC;
    private int mistakes;
    private final java.util.List<WireColor> cutOk = new java.util.ArrayList<>();
    /** 클리어한 방 -> 얻은 전선 (/clear 로 채우고, 들키면 비운다) */
    private final java.util.Map<Room, WireColor> wires = new java.util.EnumMap<>(Room.class);
    private JButton readyBtn;
    private JLabel readyLabel;
    private boolean started;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new GameClient().showLogin());
    }

    // ================= 00 접속과 역할 선택 =================

    private void showLogin() {
        loginFrame = new JFrame("COOP DEFUSE - 접속");
        loginFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JPanel root = new JPanel(null);
        root.setBackground(UiStyle.BG);
        root.setPreferredSize(new Dimension(1032, 580));
        root.add(at(buildConnectSide(), 24, 24, 480, 532));
        root.add(at(buildRoleSide(), 528, 24, 480, 532));

        loginFrame.setContentPane(root);
        loginFrame.pack();
        loginFrame.setResizable(false);
        loginFrame.setLocationRelativeTo(null);
        loginFrame.setVisible(true);
        nickField.requestFocusInWindow();
    }

    /** 왼쪽: 큰 제목, 폭탄 그림, 작전 서버에 연결 */
    private JPanel buildConnectSide() {
        JPanel p = panel(UiStyle.PANEL);
        p.add(at(label("COOP", UiStyle.sans(Font.BOLD, 50), UiStyle.TEXT), 32, 28, 240, 60));
        p.add(at(label("DEFUSE", UiStyle.sans(Font.BOLD, 50), UiStyle.ACCENT), 32, 82, 240, 60));
        p.add(at(label("하나의 폭탄, 두 개의 시선.", UiStyle.sans(Font.BOLD, 18), UiStyle.TEXT), 32, 152, 260, 26));
        p.add(at(label("말하지 않으면, 해체할 수 없다.", UiStyle.sans(Font.PLAIN, 14), UiStyle.SUBTEXT), 32, 180, 260, 20));
        p.add(at(new Pic("keyart.png"), 250, 30, 210, 160));

        JPanel box = panel(CELL);
        box.add(at(label("작전 서버에 연결", UiStyle.sans(Font.BOLD, 17), UiStyle.TEXT), 18, 14, 300, 24));
        box.add(at(label("서버 주소", UiStyle.sans(Font.PLAIN, 12), UiStyle.SUBTEXT), 18, 48, 200, 16));
        box.add(at(label("포트", UiStyle.sans(Font.PLAIN, 12), UiStyle.SUBTEXT), 300, 48, 100, 16));
        hostField = field(Constants.DEFAULT_HOST);
        portField = field(String.valueOf(Constants.PORT));
        box.add(at(hostField, 18, 66, 270, 36));
        box.add(at(portField, 300, 66, 98, 36));
        box.add(at(label("호출명 (공백 없이)", UiStyle.sans(Font.PLAIN, 12), UiStyle.SUBTEXT), 18, 112, 200, 16));
        nickField = field("");
        nickField.addActionListener(e -> tryLogin());
        box.add(at(nickField, 18, 130, 380, 36));
        connectBtn = new FlatButton("서버 연결 →");
        connectBtn.setFont(UiStyle.sans(Font.BOLD, 16));
        connectBtn.addActionListener(e -> connect());
        box.add(at(connectBtn, 18, 182, 380, 44));
        connectState = label(" ", UiStyle.sans(Font.PLAIN, 13), UiStyle.SUBTEXT);
        box.add(at(connectState, 18, 232, 380, 20));
        p.add(at(box, 32, 222, 416, 262));
        setConnectButton(false);

        p.add(at(label("2 PLAYERS   /   TCP CONNECTION   /   TEAM TIMEOUT", UiStyle.mono(Font.PLAIN, 11), UiStyle.SUBTEXT),
                32, 498, 416, 18));
        return p;
    }

    /** 오른쪽: 역할 카드 두 장과 선택 완료 */
    private JPanel buildRoleSide() {
        JPanel p = panel(UiStyle.PANEL);
        JPanel head = panel(new Color(0x1C3046));
        head.setBorder(null);
        head.add(at(label("CLIENT", UiStyle.mono(Font.BOLD, 11), UiStyle.ACCENT), 20, 10, 200, 14));
        head.add(at(label("역할을 선택하세요", UiStyle.sans(Font.BOLD, 17), UiStyle.TEXT), 20, 26, 300, 24));
        p.add(at(head, 1, 1, 478, 60));

        p.add(at(label("같은 목표, 다른 정보", UiStyle.sans(Font.BOLD, 22), UiStyle.TEXT), 20, 78, 400, 30));
        p.add(at(label("각 역할은 한 명만 선택할 수 있습니다.", UiStyle.sans(Font.PLAIN, 14), UiStyle.SUBTEXT), 20, 108, 400, 20));

        p.add(at(roleCard(Role.DEFUSER), 20, 142, 212, 296));
        p.add(at(roleCard(Role.EXPERT), 248, 142, 212, 296));

        roleState = label(" ", UiStyle.sans(Font.PLAIN, 13), UiStyle.SUBTEXT);
        p.add(at(roleState, 20, 446, 440, 20));
        loginBtn = new FlatButton("선택 완료 →");
        loginBtn.setFont(UiStyle.sans(Font.BOLD, 16));
        loginBtn.setBackground(UiStyle.ACCENT);
        loginBtn.setForeground(UiStyle.BG);
        loginBtn.addActionListener(e -> tryLogin());
        p.add(at(loginBtn, 20, 472, 440, 44));
        selectRole(Role.DEFUSER);
        return p;
    }

    private JPanel roleCard(Role r) {
        boolean d = r == Role.DEFUSER;
        JPanel c = panel(CELL);
        c.add(at(new Pic(d ? "defuser_down.png" : "cctv.png"), 56, 12, 100, 100));
        c.add(at(label(d ? "01 / DEFUSER" : "02 / EXPERT", UiStyle.mono(Font.BOLD, 11), d ? UiStyle.ACCENT : UiStyle.INFO), 16, 122, 180, 14));
        c.add(at(label(d ? "해체반" : "전문가", UiStyle.sans(Font.BOLD, 22), UiStyle.TEXT), 16, 140, 180, 30));
        c.add(at(multiline(d ? "복도를 탐색하고 경비를 피하며 세 방의 미션과 전선 수집을 담당합니다."
                             : "서버실에서 전체 맵을 감시하고 매뉴얼 해독과 CCTV 제어를 담당합니다.", 13), 16, 174, 182, 64));
        JButton b = new FlatButton("");
        b.setFont(UiStyle.sans(Font.BOLD, 14));
        b.addActionListener(e -> selectRole(r));
        c.add(at(b, 16, 244, 180, 38));
        if (d) { defuserCard = c; defuserPick = b; } else { expertCard = c; expertPick = b; }
        return c;
    }

    /** 역할 카드 고르기 (서버에 보내는 건 "선택 완료"를 눌렀을 때) */
    private void selectRole(Role r) {
        chosenRole = r;
        styleCard(defuserCard, defuserPick, r == Role.DEFUSER, "해체반");
        styleCard(expertCard, expertPick, r == Role.EXPERT, "전문가");
    }

    private static void styleCard(JPanel card, JButton b, boolean on, String name) {
        card.setBackground(on ? new Color(0x263A2E) : CELL);
        card.setBorder(BorderFactory.createLineBorder(on ? UiStyle.ACCENT : UiStyle.LINE));
        b.setText(on ? name + " 선택됨 ✓" : name + " 선택");
        b.setBackground(on ? UiStyle.ACCENT : UiStyle.LINE);
        b.setForeground(on ? UiStyle.BG : UiStyle.TEXT);
    }

    private void setConnectButton(boolean connected) {
        connectBtn.setEnabled(!connected);
        connectBtn.setText(connected ? "서버 연결됨 ✓" : "서버 연결 →");
        connectBtn.setBackground(connected ? UiStyle.LINE : UiStyle.ACCENT);
        connectBtn.setForeground(connected ? UiStyle.ACCENT : UiStyle.BG);
        hostField.setEditable(!connected);
        portField.setEditable(!connected);
    }

    /** "서버 연결": 소켓을 열고 수신 스레드를 시작한다. 이미 연결돼 있으면 true. */
    private boolean connect() {
        if (socket != null) return true;
        String host = hostField.getText().trim();
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException e) {
            connectState.setText("포트는 숫자로 입력하세요.");
            connectState.setForeground(UiStyle.DANGER);
            return false;
        }
        if (!openSocket(host, port)) {
            connectState.setText("서버에 연결할 수 없습니다 (" + host + " : " + port + ")");
            connectState.setForeground(UiStyle.DANGER);
            return false;
        }
        connectState.setText("연결됨 · " + host + " : " + port + "  이제 역할을 고르세요.");
        connectState.setForeground(UiStyle.ACCENT);
        setConnectButton(true);
        return true;
    }

    /** 소켓을 열고 ListenNetwork 를 시작한다. 실패하면 false. (접속 화면과 "다시 연결"이 같이 쓴다) */
    private boolean openSocket(String host, int port) {
        try {
            Socket s = new Socket(host, port);
            out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), Constants.CHARSET), true);
            BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), Constants.CHARSET));
            socket = s;
            serverHost = host;
            serverPort = port;
            new ListenNetwork(in, this).start();
            return true;
        } catch (IOException e) {
            socket = null;
            out = null;
            return false;
        }
    }

    /** "선택 완료": 연결이 안 돼 있으면 먼저 연결하고 /login 닉네임 역할 */
    private void tryLogin() {
        String nick = nickField.getText().trim();
        if (nick.isEmpty() || nick.contains(" ")) {
            roleState.setText("호출명을 공백 없이 입력하세요.");
            roleState.setForeground(UiStyle.DANGER);
            nickField.requestFocusInWindow();
            return;
        }
        if (!connect()) return;
        nickname = nick;
        loginBtn.setEnabled(false);
        roleState.setText((chosenRole == Role.DEFUSER ? "해체반" : "전문가") + "으로 접속하는 중...");
        roleState.setForeground(UiStyle.SUBTEXT);
        send(Protocol.make(Protocol.LOGIN, nick, chosenRole));
    }

    // ================= 보내기 =================

    /** 서버로 한 줄 보낸다. 다른 패널(HallPanel 등)도 이걸로 보낸다. */
    public synchronized void send(String msg) {
        if (out != null) out.println(msg);
    }

    // ================= 서버 메시지 처리 (ListenNetwork 가 EDT 에서 부른다) =================

    void onJoined(Role r) {
        role = r;
        if (loginFrame != null) {
            loginFrame.dispose();
            loginFrame = null;
        }
        if (mainFrame != null) {   // "다시 연결": 창을 새로 만든다 (지난 판 화면은 버린다)
            mainFrame.dispose();
            mainFrame = null;
            started = false;
        }
        reconnecting = false;
        buildMain();
        chatPanel.appendSystem(nickname + " 님, " + (r == Role.DEFUSER ? "해체반으로" : "전문가로") + " 접속했습니다.");
    }

    void onError(String reason) {
        if (mainFrame == null && loginFrame != null) {
            // 접속 화면: 다른 역할로 다시 시도할 수 있게 한다.
            loginBtn.setEnabled(true);
            roleState.setText("접속 거절: " + reason);
            roleState.setForeground(UiStyle.DANGER);
        } else if (reconnecting) {
            // 다시 연결했는데 로그인이 거절됨 (그 역할을 다른 사람이 잡았다 등)
            reconnecting = false;
            lostRetry.setEnabled(true);
            lostState.setText("다시 연결 거절: " + reason);
        } else if (chatPanel != null) {
            chatPanel.appendSystem(reason);
        }
    }

    void onStart() {
        started = true;
        topBar.setPlace("복도");
        statusBar.resetAll();
        wires.clear();
        mistakes = 0;
        cutOk.clear();
        timeLeft = Constants.TIME_LIMIT_SEC;
        topBar.setTitleText("COOP DEFUSE");
        // 지난 판이 방 안에서 끝났으면 복도 화면에 방이 남아 있다 (/exit 를 못 받음). 새 판은 복도에서.
        hallPanel.setRoom(null);
        puzzleRoom = null;
        hallPanel.setLocked(true);   // 카드키도 처음으로 (서버 FieldState.reset 과 같이)
        showCard(CARD_HALL);
        if (expertPanel != null) expertPanel.newGame();
        chatPanel.appendSystem("게임 시작! 제한 시간 " + Constants.TIME_LIMIT_SEC / 60 + "분");
        hallPanel.requestFocusInWindow();
    }

    void onTimer(int sec) {
        timeLeft = sec;
        topBar.setTime(sec);
    }

    void onChat(String who, String text) {
        chatPanel.appendChat(who, text);
    }

    /** /result win | /result lose time|mistake : 결과 화면으로 바꾼다. */
    void onResult(String result, String reason) {
        boolean win = Protocol.WIN.equals(result);
        started = false;
        puzzleRoom = null;
        warehouseGame.stop();
        officeGame.stop();
        StringBuilder names = new StringBuilder();
        for (WireColor c : cutOk) names.append(names.length() == 0 ? "" : " · ").append(LobbyGame.wireName(c));
        resultPanel.show(win, reason, timeLeft, mistakes, cutOk.size(), names.toString());
        topBar.setPlace("RESULT");
        topBar.setTitleText(win ? "작전 종료 · 해체 성공" : "작전 종료 · 해체 실패");
        showCard(CARD_RESULT);
        chatPanel.appendSystem(win ? "해체 성공!"
                : "해체 실패 (" + ("mistake".equals(reason) ? "실수 " + Constants.MAX_MISTAKES + "회" : "시간 종료") + ")");
    }

    /** /cut 색 ok|bad : 전문가가 전선을 잘랐다 */
    void onCut(WireColor c, boolean ok) {
        if (ok && !cutOk.contains(c)) cutOk.add(c);
        if (expertPanel != null) expertPanel.onCut(c, ok);
        chatPanel.appendSystem(LobbyGame.wireName(c) + " 전선 절단 " + (ok ? "성공" : "실패 (다른 색)"));
    }

    /** 결과 화면 버튼: 브리핑으로 돌아간다. retry 면 바로 준비 완료(/ready)까지 보낸다. */
    private void backToBriefing(boolean retry) {
        resultPanel.disableButtons();
        topBar.setPlace("대기실");
        topBar.setTitleText("COOP DEFUSE");
        setWaiting(retry);
        if (retry) send(Protocol.make(Protocol.READY));
        showCard(CARD_BRIEFING);
    }

    /**
     * 브리핑의 준비 버튼 모양. 누르기 전에는 "준비 완료"(눌러야 하는 버튼), 누른 뒤에는 "준비됨 ✓"(회색).
     * 예전에는 누른 쪽도 글자와 색이 그대로라, 한 명만 "다시 도전하기"를 눌러도 두 화면이 똑같이 "준비 완료"로 보였다.
     */
    private void setWaiting(boolean waiting) {
        readyBtn.setEnabled(!waiting);
        readyBtn.setText(waiting ? "준비됨 ✓" : "브리핑 확인 · 준비 완료 →");
        readyBtn.setBackground(waiting ? UiStyle.LINE : UiStyle.ACCENT);
        readyBtn.setForeground(waiting ? UiStyle.ACCENT : UiStyle.BG);
        readyLabel.setText(waiting ? "상대가 준비하기를 기다리는 중..." : "두 명 모두 준비하면 작전을 시작합니다.");
    }

    /** /puzzle 방 값... : 해체반에게 온 미니게임 문제. 그 방 화면으로 바꾼다. */
    void onPuzzle(String[] a) {
        Room r = Room.valueOf(a[0]);
        WireColor wire = WireColor.valueOf(a[1]);
        boolean fresh = puzzleRoom != r;   // 방에 막 들어왔다 (사무실은 누를 때마다 다시 온다)
        puzzleRoom = r;
        String[] v = java.util.Arrays.copyOfRange(a, 2, a.length);
        switch (r) {
            case LOBBY:
                lobbyGame.showPuzzle(wire, v);
                topBar.setTitleText("로비 · 금고 기호 변환");
                showCard(CARD_LOBBY);
                break;
            case WAREHOUSE:
                if (fresh) warehouseGame.showPuzzle(wire, v);
                topBar.setTitleText("창고 · 모스 신호 해독");
                showCard(CARD_WAREHOUSE);
                break;
            case OFFICE:
                officeGame.showPuzzle(wire, v[0], Integer.parseInt(v[1]), Integer.parseInt(v[2]), Integer.parseInt(v[3]), fresh);
                topBar.setTitleText("사무실 · 회로 스위치");
                showCard(CARD_OFFICE);
                break;
            default:
        }
    }

    /** /manual 방 값... : 전문가에게 온 매뉴얼. ExpertPanel 의 매뉴얼 탭을 그 방 매뉴얼로 바꾸고 그 탭을 연다. */
    void onManual(String[] a) {
        Room r = Room.valueOf(a[0]);
        switch (r) {
            case LOBBY:
                lobbyGame.showManual(LobbyGame.parseTable(a, 1));
                manualRoom = "로비";
                expertPanel.setManual(lobbyGame);
                break;
            case WAREHOUSE:
                warehouseGame.showManual(WarehouseGame.parseTable(a, 1));
                manualRoom = "창고";
                expertPanel.setManual(warehouseGame);
                break;
            case OFFICE:
                officeGame.showManual(OfficeGame.parseTable(a, 1));
                manualRoom = "사무실";
                expertPanel.setManual(officeGame);
                break;
            default:
        }
    }

    private String manualRoom = "";

    /** 전문가 제목줄: 매뉴얼 탭이면 "매뉴얼 · 방", 관제 탭이면 "서버실 · 건물 전체 관제" */
    private void updateExpertTitle() {
        if (!started) return;
        switch (expertPanel.getShown()) {
            case MANUAL: topBar.setTitleText("매뉴얼 · " + manualRoom); break;
            case BOMB:   topBar.setTitleText("서버실 · 폭탄 해체"); break;
            default:     topBar.setTitleText("서버실 · 건물 전체 관제");
        }
    }

    /** /clear 방 색 : 미션 클리어, 전선 획득. 같은 방이 다시 와도 한 번만 센다. */
    void onClear(Room r, WireColor c) {
        boolean first = wires.put(r, c) == null;
        statusBar.setRoomCleared(r, true);
        statusBar.setWires(wires.size());
        if (r == Room.LOBBY) lobbyGame.setCleared(c);
        else if (r == Room.WAREHOUSE) warehouseGame.setCleared(c);
        else if (r == Room.OFFICE) officeGame.setCleared(c);
        if (expertPanel != null) expertPanel.setCollected(wires);
        if (first) {
            chatPanel.appendSystem(StatusBar.roomName(r) + " 클리어! " + LobbyGame.wireName(c) + " 전선을 얻었습니다 ("
                    + wires.size() + "/" + Constants.WIRES_TO_COLLECT + ").");
        }
    }

    /** /mistake 실수 수 */
    void onMistake(int n) {
        mistakes = n;
        statusBar.setMistakes(n);
        if (expertPanel != null) expertPanel.setMistakes(n);
        if (puzzleRoom == Room.LOBBY) lobbyGame.setWrong(n);
        else if (puzzleRoom == Room.WAREHOUSE) warehouseGame.setWrong(n);
        else if (puzzleRoom == Room.OFFICE) officeGame.setWrong(n);
        chatPanel.appendSystem("틀렸습니다. 실수 " + n + "/" + Constants.MAX_MISTAKES);
    }

    /** 들켰을 때: 모은 전선을 비운다. (상태 줄 표시는 하늘 onCaught 가 처음으로 돌린다) */
    void clearWires() {
        wires.clear();
        cutOk.clear();
        if (expertPanel != null) {
            expertPanel.newGame();          // 폭탄도 처음으로 (서버 MissionState.reset 과 같이)
            expertPanel.setMistakes(mistakes);
        }
    }

    /** 해체반이 방에서 나왔거나 들켰을 때: 가운데를 복도로 되돌린다. */
    void onRoomExit() {
        puzzleRoom = null;
        warehouseGame.stop();   // 깜빡임, 남은 시간 표시 멈춤
        officeGame.stop();
        if (!started) return;
        if (expertPanel != null) {
            expertPanel.setManual(null);   // 관제 탭으로
            return;
        }
        topBar.setTitleText("COOP DEFUSE");
        showCard(CARD_HALL);
        hallPanel.requestFocusInWindow();
    }

    /** 연결이 끊겼을 때: 게임 중이면 12 연결 끊김 화면으로, 접속 화면이면 다시 연결할 수 있게 */
    void onDisconnected() {
        socket = null;
        out = null;
        if (mainFrame != null) {
            started = false;
            reconnecting = false;
            if (warehouseGame != null) warehouseGame.stop();
            if (officeGame != null) officeGame.stop();
            lostServer.setText(serverHost + " : " + serverPort);
            lostState.setText("응답 없음 · 서버가 켜져 있는지 확인한 뒤 다시 연결하세요.");
            lostRetry.setEnabled(true);
            topBar.setPlace("CONNECTION");
            topBar.setTitleText("서버 연결 확인");
            chatPanel.appendSystem("서버와 연결이 끊어졌습니다.");
            showCard(CARD_LOST);
        } else if (loginFrame != null) {
            setConnectButton(false);
            loginBtn.setEnabled(true);
            connectState.setText("서버와 연결이 끊어졌습니다. 다시 연결하세요.");
            connectState.setForeground(UiStyle.DANGER);
        }
    }

    /** 12 연결 끊김: "다시 연결". 같은 서버, 같은 호출명과 역할로 다시 /login 한다. */
    private void reconnect() {
        lostRetry.setEnabled(false);
        if (socket == null && !openSocket(serverHost, serverPort)) {
            lostRetry.setEnabled(true);
            lostState.setText("아직 연결할 수 없습니다. 서버를 켠 뒤 다시 눌러 주세요.");
            return;
        }
        reconnecting = true;
        lostState.setText("다시 연결하는 중...");
        send(Protocol.make(Protocol.LOGIN, nickname, role));
    }

    /** 12 연결 끊김: "접속 화면으로 돌아가기" */
    private void backToLogin() {
        if (socket != null) {
            try {
                socket.close();   // 수신 스레드가 끝나며 onDisconnected 가 한 번 더 오지만 mainFrame 이 없어 무시된다
            } catch (IOException ignored) {
            }
        }
        socket = null;
        out = null;
        reconnecting = false;
        started = false;
        mainFrame.dispose();
        mainFrame = null;
        showLogin();
        nickField.setText(nickname);
        selectRole(role);
    }

    /** 12 연결 끊김 화면 */
    private JPanel buildLost() {
        JPanel p = panel(UiStyle.PANEL);
        p.add(at(label("CONNECTION LOST", UiStyle.mono(Font.BOLD, 14), UiStyle.DANGER), 32, 26, 400, 20));
        p.add(at(label("서버와 연결이 끊겼습니다.", UiStyle.sans(Font.BOLD, 30), UiStyle.TEXT), 32, 52, 700, 42));
        p.add(at(multiline("입력한 서버 주소와 네트워크 상태를 확인하세요.<br>"
                + "현재 게임 상태를 확인할 수 없어 조작을 잠시 막았습니다.", 15), 32, 102, 700, 46));
        JPanel box = panel(CELL);
        box.add(at(label("SERVER", UiStyle.mono(Font.BOLD, 11), UiStyle.SUBTEXT), 18, 12, 200, 14));
        lostServer = label(" ", UiStyle.mono(Font.BOLD, 24), UiStyle.TEXT);
        box.add(at(lostServer, 18, 30, 700, 34));
        lostState = label(" ", UiStyle.sans(Font.PLAIN, 13), UiStyle.DANGER);
        box.add(at(lostState, 18, 66, 700, 20));
        p.add(at(box, 32, 162, UiStyle.CENTER_W - 64, 98));

        lostRetry = new FlatButton("다시 연결");
        lostRetry.setFont(UiStyle.sans(Font.BOLD, 16));
        lostRetry.setBackground(UiStyle.ACCENT);
        lostRetry.setForeground(UiStyle.BG);
        lostRetry.addActionListener(e -> reconnect());
        p.add(at(lostRetry, 32, 280, UiStyle.CENTER_W - 64, 44));
        JButton back = new FlatButton("접속 화면으로 돌아가기");
        back.setFont(UiStyle.sans(Font.BOLD, 16));
        back.setBackground(UiStyle.LINE);
        back.setForeground(UiStyle.TEXT);
        back.addActionListener(e -> backToLogin());
        p.add(at(back, 32, 334, UiStyle.CENTER_W - 64, 44));
        p.add(at(label("다시 연결하면 대기실에서 새로 시작합니다. 상대도 다시 준비를 눌러야 합니다.",
                UiStyle.sans(Font.PLAIN, 13), UiStyle.SUBTEXT), 32, 390, UiStyle.CENTER_W - 64, 20));
        return p;
    }

    // ================= 메인 창 =================

    private void buildMain() {
        mainFrame = new JFrame("COOP DEFUSE - " + nickname + " (" + role + ")");
        mainFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        topBar = new TopBar();
        topBar.setRole(role);
        topBar.setTime(Constants.TIME_LIMIT_SEC);
        statusBar = new StatusBar();
        chatPanel = new ChatPanel(text -> send(Protocol.make(Protocol.CHAT, text)));

        // 가운데 카드
        cards = new CardLayout();
        center = new JPanel(cards);
        center.setBackground(UiStyle.BG);
        boolean expert = role == Role.EXPERT;
        int centerH = UiStyle.MAP_AREA_H + (expert ? ExpertPanel.TAB_H : 0);
        center.setPreferredSize(new Dimension(UiStyle.MAP_AREA_W + UiStyle.GAP + UiStyle.SIDE_W, centerH));
        center.add(buildBriefing(), CARD_BRIEFING);
        // 해체반은 복도 카드에 HallPanel, 전문가는 ExpertPanel(탭) 안 관제 탭에 HallPanel(EXPERT)
        hallPanel = new HallPanel(role);
        lobbyGame = new LobbyGame(role);
        lobbyGame.setSender(this::send);
        warehouseGame = new WarehouseGame(role);
        warehouseGame.setSender(this::send);
        officeGame = new OfficeGame(role);
        officeGame.setSender(this::send);
        if (expert) {
            expertPanel = new ExpertPanel(hallPanel);
            expertPanel.setOnTabChange(this::updateExpertTitle);
            expertPanel.setSender(this::send);
            center.add(expertPanel, CARD_HALL);
        } else {
            center.add(hallPanel, CARD_HALL);
            center.add(lobbyGame, CARD_LOBBY);
            center.add(warehouseGame, CARD_WAREHOUSE);
            center.add(officeGame, CARD_OFFICE);
        }
        resultPanel = new ResultPanel(() -> backToBriefing(false), () -> backToBriefing(true));
        center.add(resultPanel, CARD_RESULT);
        center.add(buildLost(), CARD_LOST);
        cards.show(center, CARD_BRIEFING);

        JPanel south = new JPanel();
        south.setOpaque(false);
        south.setLayout(new BoxLayout(south, BoxLayout.Y_AXIS));
        south.add(statusBar);
        south.add(gap(8));
        south.add(chatPanel);

        // 전문가는 탭 줄(TAB_H)만큼 위 여백과 사이 간격을 줄여 창 높이를 맞춘다
        JPanel body = new JPanel(new BorderLayout(0, expert ? 8 : 16));
        body.setBackground(UiStyle.BG);
        body.setBorder(BorderFactory.createEmptyBorder(expert ? 4 : 16, UiStyle.PAD, UiStyle.PAD, UiStyle.PAD));
        body.add(center, BorderLayout.CENTER);
        body.add(south, BorderLayout.SOUTH);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UiStyle.BG);
        root.add(topBar, BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);

        mainFrame.setContentPane(root);
        mainFrame.pack();
        mainFrame.setResizable(false);
        mainFrame.setLocationRelativeTo(null);
        mainFrame.setVisible(true);
    }

    /** 01 브리핑: 할 일 3개, 폭탄 그림, 주의 문구, 준비 완료 버튼 */
    private JPanel buildBriefing() {
        boolean defuser = role == Role.DEFUSER;
        JPanel p = panel(UiStyle.PANEL);
        p.add(at(label(defuser ? "DEFUSER  /  작전 브리핑" : "EXPERT  /  작전 브리핑", UiStyle.mono(Font.BOLD, 12),
                defuser ? UiStyle.ACCENT : UiStyle.INFO), 28, 16, 400, 16));
        p.add(at(label(Constants.TIME_LIMIT_SEC / 60 + "분 안에, 함께 해체하라.", UiStyle.sans(Font.BOLD, 26), UiStyle.TEXT), 28, 36, 520, 36));

        String[][] tasks = {
                {"카드키 확보", "보안실에서 잠긴 세 방의 출입 권한을 얻으세요."},
                {"전선 " + Constants.WIRES_TO_COLLECT + "가닥 수집", "로비·창고·사무실의 미션을 전문가와 해결하세요."},
                {"전문가가 최종 해체", "수집한 세 가지 색만 자르세요. 순서는 무관합니다."}};
        for (int i = 0; i < tasks.length; i++) {
            int y = 86 + i * 62;
            p.add(at(label(String.format("%02d", i + 1), UiStyle.mono(Font.BOLD, 16), UiStyle.ACCENT), 28, y + 2, 40, 22));
            p.add(at(label(tasks[i][0], UiStyle.sans(Font.BOLD, 18), UiStyle.TEXT), 72, y, 420, 26));
            p.add(at(label(tasks[i][1], UiStyle.sans(Font.PLAIN, 14), UiStyle.SUBTEXT), 72, y + 28, 440, 20));
        }
        p.add(at(new Pic("keyart.png"), UiStyle.CENTER_W - 28 - 260, 64, 260, 200));

        JPanel warn = panel(new Color(0x3A2C26));
        warn.setBorder(null);
        warn.add(at(label("주의  /  제한 시간 종료 또는 실수 " + Constants.MAX_MISTAKES + "회 = 작전 실패",
                UiStyle.sans(Font.BOLD, 15), new Color(0xFFB07A)), 16, 8, UiStyle.CENTER_W - 88, 22));
        warn.add(at(label(defuser ? "들키면 카드키·미션·전선이 처음으로 돌아가며, 시간은 계속 흐릅니다."
                        : "해체반은 문제를, 전문가는 해설을 봅니다. 화면에 보이는 것을 말로 주고받으세요.",
                UiStyle.sans(Font.PLAIN, 13), UiStyle.TEXT), 16, 30, UiStyle.CENTER_W - 88, 20));
        p.add(at(warn, 28, 290, UiStyle.CENTER_W - 56, 58));

        readyBtn = new FlatButton("");
        readyBtn.setFont(UiStyle.sans(Font.BOLD, 16));
        readyBtn.addActionListener(e -> {
            send(Protocol.make(Protocol.READY));
            setWaiting(true);
        });
        p.add(at(readyBtn, 28, 360, 440, 46));
        readyLabel = label(" ", UiStyle.sans(Font.PLAIN, 14), UiStyle.SUBTEXT);
        p.add(at(readyLabel, 484, 360, UiStyle.CENTER_W - 28 - 484, 46));
        setWaiting(false);
        return p;
    }

    /** 가운데 영역을 그 카드로 바꾼다. */
    public void showCard(String name) {
        cards.show(center, name);
    }

    public Role getRole() { return role; }
    public boolean isStarted() { return started; }
    public TopBar getTopBar() { return topBar; }
    public StatusBar getStatusBar() { return statusBar; }
    public ChatPanel getChatPanel() { return chatPanel; }
    public HallPanel getHallPanel() { return hallPanel; }

    // ================= 작은 도우미 =================

    /** 그림 하나를 비율을 지켜 칸 안 가운데에 그린다. 파일이 없으면 아무것도 안 그린다. */
    static class Pic extends javax.swing.JComponent {
        private final String file;

        Pic(String file) {
            this.file = file;
        }

        @Override
        protected void paintComponent(java.awt.Graphics g0) {
            java.awt.image.BufferedImage img = Images.get(file);
            if (img == null) return;
            java.awt.Graphics2D g = (java.awt.Graphics2D) g0.create();
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            double k = Math.min(getWidth() / (double) img.getWidth(), getHeight() / (double) img.getHeight());
            int w = (int) (img.getWidth() * k), h = (int) (img.getHeight() * k);
            g.drawImage(img, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
            g.dispose();
        }
    }

    private static JPanel panel(Color bg) {
        JPanel p = new JPanel(null);
        p.setBackground(bg);
        p.setBorder(BorderFactory.createLineBorder(UiStyle.LINE));
        return p;
    }

    private static <T extends javax.swing.JComponent> T at(T c, int x, int y, int w, int h) {
        c.setBounds(x, y, w, h);
        return c;
    }

    private static JLabel multiline(String html, int size) {
        JLabel l = label("<html>" + html + "</html>", UiStyle.sans(Font.PLAIN, size), UiStyle.SUBTEXT);
        l.setVerticalAlignment(JLabel.TOP);
        return l;
    }

    private static JLabel label(String text, Font f, java.awt.Color c) {
        JLabel l = new JLabel(text);
        l.setFont(f);
        l.setForeground(c);
        return l;
    }

    private static JTextField field(String text) {
        JTextField t = new JTextField(text, 18);
        t.setFont(UiStyle.sans(Font.PLAIN, 16));
        t.setBackground(UiStyle.PANEL);
        t.setForeground(UiStyle.TEXT);
        t.setCaretColor(UiStyle.TEXT);
        t.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UiStyle.LINE),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        t.setMaximumSize(new Dimension(Integer.MAX_VALUE, t.getPreferredSize().height));
        return t;
    }

    private static JRadioButton radio(String text) {
        JRadioButton b = new JRadioButton(text);
        b.setFont(UiStyle.sans(Font.PLAIN, 16));
        b.setForeground(UiStyle.TEXT);
        b.setOpaque(false);
        b.setFocusPainted(false);
        return b;
    }

    private static Component gap(int h) {
        JPanel g = new JPanel();
        g.setOpaque(false);
        g.setPreferredSize(new Dimension(1, h));
        g.setMaximumSize(new Dimension(Integer.MAX_VALUE, h));
        return g;
    }
}
