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
 *     가운데 840x430은 CardLayout으로 바꾼다 (showCard). 처음은 브리핑(준비 완료 버튼 -> /ready).
 *     /start 가 오면 복도 카드(HallPanel)로 바꾼다.
 *     카드: 복도 HallPanel, 보안실 SecurityPanel (하늘) / 방 화면, 폭탄, 전문가 ExpertPanel, 결과 ResultPanel (동건).
 */
public class GameClient {
    // ---- 가운데 카드 이름 ----
    public static final String CARD_BRIEFING = "BRIEFING";
    public static final String CARD_HALL = "HALL";
    public static final String CARD_LOBBY = "LOBBY";      // 12주차: 로비 금고 (해체반 문제 / 전문가 매뉴얼)
    public static final String CARD_RESULT = "RESULT";    // 12주차: 성공·실패

    private Socket socket;
    private PrintWriter out;
    private Role role;
    private String nickname;

    // 접속 화면
    private JFrame loginFrame;
    private JTextField hostField;
    private JTextField nickField;
    private JRadioButton defuserBtn;
    private JButton connectBtn;

    // 메인 창
    private JFrame mainFrame;
    private TopBar topBar;
    private StatusBar statusBar;
    private ChatPanel chatPanel;
    private JPanel center;
    private CardLayout cards;
    private HallPanel hallPanel;
    private LobbyGame lobbyGame;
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

    // ================= 접속 화면 =================

    private void showLogin() {
        loginFrame = new JFrame("COOP DEFUSE - 접속");
        loginFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(UiStyle.BG);
        p.setBorder(BorderFactory.createEmptyBorder(32, 48, 32, 48));

        JLabel title = label("COOP DEFUSE", UiStyle.sans(Font.BOLD, 32), UiStyle.ACCENT);
        JLabel sub = label("2인 협동 폭탄 해체", UiStyle.sans(Font.PLAIN, 16), UiStyle.SUBTEXT);

        hostField = field(Constants.DEFAULT_HOST);
        nickField = field("");

        defuserBtn = radio("해체반 DEFUSER");
        JRadioButton expertBtn = radio("전문가 EXPERT");
        ButtonGroup g = new ButtonGroup();
        g.add(defuserBtn);
        g.add(expertBtn);
        defuserBtn.setSelected(true);
        JPanel roles = new JPanel(new GridLayout(1, 2, 8, 0));
        roles.setOpaque(false);
        roles.add(defuserBtn);
        roles.add(expertBtn);

        connectBtn = new JButton("접속");
        connectBtn.setFont(UiStyle.sans(Font.BOLD, 16));
        connectBtn.setBackground(UiStyle.ACCENT);
        connectBtn.setForeground(UiStyle.BG);
        connectBtn.setFocusPainted(false);
        connectBtn.addActionListener(e -> tryLogin());
        nickField.addActionListener(e -> tryLogin());

        p.add(title);
        p.add(sub);
        p.add(gap(24));
        p.add(label("서버 주소", UiStyle.sans(Font.PLAIN, 14), UiStyle.TEXT));
        p.add(hostField);
        p.add(gap(12));
        p.add(label("닉네임 (공백 없이)", UiStyle.sans(Font.PLAIN, 14), UiStyle.TEXT));
        p.add(nickField);
        p.add(gap(12));
        p.add(label("역할", UiStyle.sans(Font.PLAIN, 14), UiStyle.TEXT));
        p.add(roles);
        p.add(gap(24));
        p.add(connectBtn);
        for (Component c : p.getComponents()) ((javax.swing.JComponent) c).setAlignmentX(Component.LEFT_ALIGNMENT);

        loginFrame.setContentPane(p);
        loginFrame.pack();
        loginFrame.setResizable(false);
        loginFrame.setLocationRelativeTo(null);
        loginFrame.setVisible(true);
    }

    private void tryLogin() {
        String nick = nickField.getText().trim();
        if (nick.isEmpty() || nick.contains(" ")) {
            JOptionPane.showMessageDialog(loginFrame, "닉네임을 공백 없이 입력하세요.");
            return;
        }
        Role r = defuserBtn.isSelected() ? Role.DEFUSER : Role.EXPERT;

        if (socket == null) {
            try {
                socket = new Socket(hostField.getText().trim(), Constants.PORT);
                out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), Constants.CHARSET), true);
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), Constants.CHARSET));
                new ListenNetwork(in, this).start();
                hostField.setEditable(false);
            } catch (IOException e) {
                socket = null;
                JOptionPane.showMessageDialog(loginFrame, "서버에 연결할 수 없습니다: " + e.getMessage());
                return;
            }
        }
        nickname = nick;
        connectBtn.setEnabled(false);
        send(Protocol.make(Protocol.LOGIN, nick, r));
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
        buildMain();
        chatPanel.appendSystem(nickname + " 님, " + (r == Role.DEFUSER ? "해체반으로" : "전문가로") + " 접속했습니다.");
    }

    void onError(String reason) {
        if (mainFrame == null) {
            // 접속 화면: 다른 역할로 다시 시도할 수 있게 한다.
            connectBtn.setEnabled(true);
            JOptionPane.showMessageDialog(loginFrame, reason, "접속 거절", JOptionPane.WARNING_MESSAGE);
        } else {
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
        readyBtn.setEnabled(!retry);
        readyLabel.setText(retry ? "상대가 준비하기를 기다리는 중..." : " ");
        if (retry) send(Protocol.make(Protocol.READY));
        showCard(CARD_BRIEFING);
    }

    /** /puzzle 방 값... : 해체반에게 온 미니게임 문제. 그 방 화면으로 바꾼다. */
    void onPuzzle(String[] a) {
        Room r = Room.valueOf(a[0]);
        if (r == Room.LOBBY) {
            String[] symbols = java.util.Arrays.copyOfRange(a, 2, a.length);
            lobbyGame.showPuzzle(WireColor.valueOf(a[1]), symbols);
            topBar.setTitleText("로비 · 금고 기호 변환");
            showCard(CARD_LOBBY);
        }
        // 13주차: WAREHOUSE, OFFICE
    }

    /** /manual 방 값... : 전문가에게 온 매뉴얼. ExpertPanel 의 매뉴얼 탭에 넣고 그 탭을 연다. */
    void onManual(String[] a) {
        Room r = Room.valueOf(a[0]);
        if (r == Room.LOBBY) {
            lobbyGame.showManual(LobbyGame.parseTable(a, 1));
            manualRoom = "로비";
            expertPanel.setManual(lobbyGame);
        }
        // 13주차: WAREHOUSE, OFFICE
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
        if (expertPanel != null) expertPanel.setCollected(wires);
        if (first) {
            chatPanel.appendSystem(StatusBar.roomName(r) + " 클리어! " + LobbyGame.wireName(c) + " 전선을 얻었습니다 ("
                    + wires.size() + "/" + Constants.WIRES_TO_COLLECT + ").");
        }
    }

    /** /mistake 실수수 */
    void onMistake(int n) {
        mistakes = n;
        statusBar.setMistakes(n);
        if (expertPanel != null) expertPanel.setMistakes(n);
        lobbyGame.setWrong(n);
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
        if (!started) return;
        if (expertPanel != null) {
            expertPanel.setManual(null);   // 관제 탭으로
            return;
        }
        topBar.setTitleText("COOP DEFUSE");
        showCard(CARD_HALL);
        hallPanel.requestFocusInWindow();
    }

    void onDisconnected() {
        if (mainFrame != null) {
            chatPanel.appendSystem("서버와 연결이 끊어졌습니다.");
            JOptionPane.showMessageDialog(mainFrame, "서버와 연결이 끊어졌습니다.");
        } else if (loginFrame != null) {
            socket = null;
            out = null;
            hostField.setEditable(true);
            connectBtn.setEnabled(true);
            JOptionPane.showMessageDialog(loginFrame, "서버와 연결이 끊어졌습니다.");
        }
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
        if (expert) {
            expertPanel = new ExpertPanel(hallPanel);
            expertPanel.setOnTabChange(this::updateExpertTitle);
            expertPanel.setSender(this::send);
            center.add(expertPanel, CARD_HALL);
        } else {
            center.add(hallPanel, CARD_HALL);
            center.add(lobbyGame, CARD_LOBBY);
        }
        resultPanel = new ResultPanel(() -> backToBriefing(false), () -> backToBriefing(true));
        center.add(resultPanel, CARD_RESULT);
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

    /** 01 브리핑: 역할 설명과 준비 완료 버튼 */
    private JPanel buildBriefing() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBackground(UiStyle.PANEL);
        p.setBorder(BorderFactory.createLineBorder(UiStyle.LINE));

        JPanel box = new JPanel();
        box.setOpaque(false);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));

        boolean defuser = role == Role.DEFUSER;
        box.add(label("BRIEFING", UiStyle.mono(Font.BOLD, 14), defuser ? UiStyle.ACCENT : UiStyle.INFO));
        box.add(gap(8));
        box.add(label(defuser ? "당신은 해체반입니다" : "당신은 전문가입니다", UiStyle.sans(Font.BOLD, 24), UiStyle.TEXT));
        box.add(gap(16));
        String[] lines = defuser
                ? new String[]{"경비를 피해 방 3곳의 미션을 풀고 전선 색 3개를 모으세요.",
                               "보이는 범위가 좁으니 전문가의 안내를 받으세요."}
                : new String[]{"서버실에서 전체 맵과 CCTV를 보고 해체반을 안내하세요.",
                               "매뉴얼을 읽어 주고, 마지막에 폭탄 전선을 자릅니다."};
        for (String s : lines) box.add(label(s, UiStyle.sans(Font.PLAIN, 16), UiStyle.SUBTEXT));
        box.add(gap(24));

        readyBtn = new JButton("준비 완료");
        readyBtn.setFont(UiStyle.sans(Font.BOLD, 18));
        readyBtn.setBackground(UiStyle.ACCENT);
        readyBtn.setForeground(UiStyle.BG);
        readyBtn.setFocusPainted(false);
        readyLabel = label(" ", UiStyle.sans(Font.PLAIN, 14), UiStyle.SUBTEXT);
        readyBtn.addActionListener(e -> {
            send(Protocol.make(Protocol.READY));
            readyBtn.setEnabled(false);
            readyLabel.setText("상대가 준비하기를 기다리는 중...");
        });
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        row.setOpaque(false);
        row.add(readyBtn);
        box.add(row);
        box.add(gap(8));
        box.add(readyLabel);
        for (Component c : box.getComponents()) ((javax.swing.JComponent) c).setAlignmentX(Component.LEFT_ALIGNMENT);

        p.add(box);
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
