package client;

import common.Constants;
import common.Protocol;
import common.Role;
import common.WireColor;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import static client.LobbyGame.at;
import static client.LobbyGame.box;
import static client.LobbyGame.button;
import static client.LobbyGame.label;
import static client.LobbyGame.multiline;

/**
 * 담당: 동건
 * 하는 일: 사무실 회로 화면. 해체반용(3x3 램프판, 스위치 A~E)과 전문가용(스위치 연결표 매뉴얼)
 * 주차: 13주차
 *
 *  해체반: /puzzle OFFICE 색 램프9자리 누른횟수 최대횟수 남은초 를 받을 때마다 램프판을 다시 그린다.
 *          스위치를 누르면 /submit A 처럼 보낸다. 램프를 바꾸는 것은 서버다 (연결표는 해체반에게 없다).
 *          남은 시간은 받은 값에서 1초씩 줄여 보여 주기만 하고, 시간 초과 판정은 서버가 한다.
 *  전문가: /manual OFFICE A 124 B 236 ... 을 받으면 스위치마다 뒤집는 램프 3개를 보여 준다.
 *
 * 혼자 보기: java -cp bin client.OfficeGame          (해체반 화면)
 *           java -cp bin client.OfficeGame EXPERT   (전문가 연결표)
 */
public class OfficeGame extends JPanel {
    private static final int N = 9;

    private final Role role;
    private Consumer<String> sender = msg -> System.out.println("[OfficeGame] 보냄: " + msg);

    // 해체반
    private LampGrid lamps;
    private JLabel pressLabel;
    private JLabel hint;
    private JLabel wireLabel;
    private JLabel timeLabel;
    private final JButton[] switches = new JButton[Protocol.OFFICE_SWITCHES.length];
    private final Timer countdown;
    private int secLeft;
    private boolean cleared;

    // 전문가
    private final LampGrid[] maps = new LampGrid[Protocol.OFFICE_SWITCHES.length];

    public OfficeGame(Role role) {
        this.role = role;
        setLayout(null);
        setOpaque(true);
        setBackground(UiStyle.BG);
        setPreferredSize(new Dimension(UiStyle.MAP_AREA_W + UiStyle.GAP + UiStyle.SIDE_W, UiStyle.MAP_AREA_H));

        JPanel main = box();
        main.setBounds(0, 0, UiStyle.MAP_AREA_W, UiStyle.MAP_AREA_H);
        JPanel side = box();
        side.setBounds(UiStyle.MAP_AREA_W + UiStyle.GAP, 0, UiStyle.SIDE_W, UiStyle.MAP_AREA_H);
        add(main);
        add(side);

        countdown = new Timer(1000, e -> {
            if (secLeft > 0) secLeft--;
            showTime();
        });

        if (role == Role.DEFUSER) {
            buildPuzzle(main);
            buildMission(side);
        } else {
            buildManual(main);
            buildManualSide(side);
        }
    }

    public void setSender(Consumer<String> sender) {
        this.sender = sender;
    }

    // ================= 해체반: 램프판과 스위치 =================

    private void buildPuzzle(JPanel p) {
        p.add(at(label("CIRCUIT / LAMP PANEL", UiStyle.mono(Font.BOLD, 12), UiStyle.ACCENT), 20, 18, 300, 18));

        lamps = new LampGrid(64, 10, true);
        p.add(at(lamps, (UiStyle.MAP_AREA_W - lamps.side()) / 2, 40, lamps.side(), lamps.side()));

        pressLabel = label(" ", UiStyle.sans(Font.PLAIN, 15), UiStyle.TEXT);
        pressLabel.setHorizontalAlignment(JLabel.CENTER);
        p.add(at(pressLabel, 20, 260, 528, 22));

        hint = label(" ", UiStyle.sans(Font.PLAIN, 14), UiStyle.DANGER);
        hint.setHorizontalAlignment(JLabel.CENTER);
        p.add(at(hint, 20, 284, 528, 22));

        int w = 96, gap = 12;
        for (int i = 0; i < switches.length; i++) {
            String name = Protocol.OFFICE_SWITCHES[i];
            JButton b = button(name, UiStyle.LINE, UiStyle.TEXT);
            b.setFont(UiStyle.mono(Font.BOLD, 20));
            b.addActionListener(e -> {
                if (!cleared) sender.accept(Protocol.make(Protocol.SUBMIT, name));
            });
            switches[i] = b;
            p.add(at(b, 20 + i * (w + gap), 314, w, 48));
        }

        JButton exitBtn = button("방 나가기", UiStyle.LINE, UiStyle.TEXT);
        exitBtn.addActionListener(e -> sender.accept(Protocol.make(Protocol.EXIT)));
        p.add(at(exitBtn, 20, 374, 196, 40));
    }

    private void buildMission(JPanel p) {
        p.add(at(label("MISSION / 03", UiStyle.mono(Font.BOLD, 12), UiStyle.ACCENT), 16, 18, UiStyle.SIDE_W - 32, 18));
        p.add(at(label("회로 스위치", UiStyle.sans(Font.BOLD, 22), UiStyle.TEXT), 16, 50, UiStyle.SIDE_W - 32, 30));
        p.add(at(multiline("켜진 램프 번호를 전문가에게 전달하고, 안내받은 스위치를 눌러 램프를 모두 끄세요."), 16, 92, UiStyle.SIDE_W - 32, 120));
        p.add(at(label("보상 전선", UiStyle.sans(Font.PLAIN, 13), UiStyle.SUBTEXT), 16, 230, UiStyle.SIDE_W - 32, 18));
        wireLabel = label("-", UiStyle.sans(Font.BOLD, 18), UiStyle.TEXT);
        p.add(at(wireLabel, 16, 252, UiStyle.SIDE_W - 32, 26));
        p.add(at(label("남은 미션 시간", UiStyle.sans(Font.PLAIN, 13), UiStyle.SUBTEXT), 16, 320, UiStyle.SIDE_W - 32, 18));
        timeLabel = label("--:--", UiStyle.mono(Font.BOLD, 26), UiStyle.ACCENT);
        p.add(at(timeLabel, 16, 342, UiStyle.SIDE_W - 32, 34));
    }

    /**
     * /puzzle OFFICE 색 램프 누른횟수 최대횟수 남은초.
     * fresh 는 방에 막 들어왔을 때 (안내 글을 지운다). 스위치를 누른 뒤의 갱신이면 false.
     */
    public void showPuzzle(WireColor wire, String bits, int presses, int max, int sec, boolean fresh) {
        if (role != Role.DEFUSER) return;
        wireLabel.setText(LobbyGame.wireName(wire) + " / " + wire);
        wireLabel.setForeground(LobbyGame.wireColor(wire));
        lamps.setBits(bits);
        pressLabel.setText("켜진 램프를 모두 끄세요.   누른 횟수 " + presses + " / " + max);
        if (fresh) {
            cleared = false;
            hint.setText(" ");
            for (JButton b : switches) {
                b.setEnabled(true);
                b.setBackground(UiStyle.LINE);
                b.setForeground(UiStyle.TEXT);
            }
        }
        if (!cleared) {
            secLeft = sec;
            showTime();
            countdown.restart();
        }
    }

    private void showTime() {
        timeLabel.setText(String.format("%02d:%02d", secLeft / 60, secLeft % 60));
        timeLabel.setForeground(secLeft <= 20 ? UiStyle.DANGER : UiStyle.ACCENT);
    }

    /** 방에서 나오면 시간 표시를 멈춘다 (서버도 방 밖에서는 시간을 줄이지 않는다). */
    public void stop() {
        countdown.stop();
    }

    /** /clear OFFICE 색 */
    public void setCleared(WireColor wire) {
        if (role != Role.DEFUSER) return;
        cleared = true;
        countdown.stop();
        for (JButton b : switches) {
            b.setEnabled(false);
            b.setForeground(UiStyle.SUBTEXT);
        }
        pressLabel.setText("램프가 모두 꺼졌습니다.");
        hint.setText("회로 해제! " + LobbyGame.wireName(wire) + " 전선을 얻었습니다. 방을 나가세요.");
        hint.setForeground(UiStyle.ACCENT);
    }

    /** /mistake 실수수 : 횟수 초과나 시간 초과. 뒤이어 처음 상태의 /puzzle 이 온다. */
    public void setWrong(int mistakes) {
        if (role != Role.DEFUSER || cleared) return;
        hint.setText("실패! 실수 " + mistakes + "회. 램프가 처음 상태로 돌아갑니다.");
        hint.setForeground(UiStyle.DANGER);
    }

    // ================= 전문가: 스위치 연결표 =================

    private void buildManual(JPanel p) {
        p.add(at(label("스위치 연결표", UiStyle.sans(Font.BOLD, 20), UiStyle.TEXT), 20, 18, 528, 28));
        int w = 96, gap = 12;
        Color cell = new Color(0x22364C);
        for (int i = 0; i < maps.length; i++) {
            JPanel c = new JPanel(null);
            c.setBackground(cell);
            JLabel name = label(Protocol.OFFICE_SWITCHES[i], UiStyle.mono(Font.BOLD, 22), UiStyle.INFO);
            name.setHorizontalAlignment(JLabel.CENTER);
            c.add(at(name, 0, 10, w, 30));
            maps[i] = new LampGrid(22, 4, true);
            c.add(at(maps[i], (w - maps[i].side()) / 2, 52, maps[i].side(), maps[i].side()));
            p.add(at(c, 20 + i * (w + gap), 62, w, 136));
        }
        p.add(at(multiline("<span style='color:#E6EDF3'>스위치는 연결된 램프 3개를 동시에 반전합니다.</span><br><br>"
                        + "켜짐 ↔ 꺼짐 · 같은 스위치를 다시 누르면 원래대로 돌아옵니다.<br>"
                        + "해체반이 읽어 주는 켜진 램프 번호를 듣고 누를 스위치를 계산하세요.<br>"
                        + "누를 수 있는 횟수 " + Constants.OFFICE_MAX_PRESS + "번, 제한 시간 "
                        + Constants.OFFICE_TIME_SEC / 60 + "분. 넘기면 실수 +1."),
                20, 220, 528, 160));
    }

    private void buildManualSide(JPanel p) {
        p.add(at(label("MANUAL / 3", UiStyle.mono(Font.BOLD, 12), UiStyle.INFO), 16, 18, UiStyle.SIDE_W - 32, 18));
        p.add(at(label("회로 스위치", UiStyle.sans(Font.BOLD, 22), UiStyle.TEXT), 16, 50, UiStyle.SIDE_W - 32, 30));
        p.add(at(multiline("이번 판의 해설입니다. 해체반이 읽어 주는 램프 번호를 듣고 스위치를 안내하세요."), 16, 92, UiStyle.SIDE_W - 32, 120));
        p.add(at(label("정보 분리", UiStyle.sans(Font.PLAIN, 13), UiStyle.SUBTEXT), 16, 230, UiStyle.SIDE_W - 32, 18));
        p.add(at(label("문제는 보이지 않습니다.", UiStyle.sans(Font.BOLD, 16), UiStyle.INFO), 16, 252, UiStyle.SIDE_W - 32, 26));
        p.add(at(label("난이도", UiStyle.sans(Font.PLAIN, 13), UiStyle.SUBTEXT), 16, 320, UiStyle.SIDE_W - 32, 18));
        p.add(at(label("HIGH", UiStyle.mono(Font.BOLD, 24), UiStyle.ACCENT), 16, 342, UiStyle.SIDE_W - 32, 32));
    }

    /** /manual OFFICE A 124 B 236 ... : 스위치 -> 램프 번호 */
    public void showManual(Map<String, String> table) {
        if (role != Role.EXPERT) return;
        for (int i = 0; i < maps.length; i++) {
            String nums = table.getOrDefault(Protocol.OFFICE_SWITCHES[i], "");
            char[] bits = "000000000".toCharArray();
            for (char c : nums.toCharArray()) {
                int k = c - '1';
                if (k >= 0 && k < N) bits[k] = '1';
            }
            maps[i].setBits(new String(bits));
        }
    }

    // ================= 3x3 램프판 =================

    /** 램프 9개. bits 는 "110001101" (1번 램프가 맨 앞, 1이면 켜짐). */
    static class LampGrid extends JComponent {
        private final int cell, gap;
        private final boolean numbers;
        private String bits = "000000000";

        LampGrid(int cell, int gap, boolean numbers) {
            this.cell = cell;
            this.gap = gap;
            this.numbers = numbers;
        }

        int side() {
            return cell * 3 + gap * 2;
        }

        void setBits(String b) {
            if (b != null && b.length() == N) bits = b;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setFont(UiStyle.mono(Font.BOLD, Math.max(10, cell * 20 / 64)));
            FontMetrics fm = g.getFontMetrics();
            for (int i = 0; i < N; i++) {
                int x = (i % 3) * (cell + gap), y = (i / 3) * (cell + gap);
                boolean on = bits.charAt(i) == '1';
                g.setColor(on ? UiStyle.ACCENT : new Color(0x2A3B4E));
                g.fillRoundRect(x, y, cell, cell, 8, 8);
                if (numbers) {
                    String s = String.valueOf(i + 1);
                    g.setColor(on ? UiStyle.BG : UiStyle.SUBTEXT);
                    g.drawString(s, x + (cell - fm.stringWidth(s)) / 2, y + (cell - fm.getHeight()) / 2 + fm.getAscent());
                }
            }
            g.dispose();
        }
    }

    /** "/manual OFFICE A 124 B 236 ..." 의 값 부분(방 뒤)을 읽는다. */
    public static Map<String, String> parseTable(String[] a, int from) {
        Map<String, String> t = new LinkedHashMap<>();
        for (int i = from; i + 1 < a.length; i += 2) t.put(a[i], a[i + 1]);
        return t;
    }

    // ================= 혼자 보기 (서버 없이) =================

    public static void main(String[] args) {
        Role r = args.length > 0 && "EXPERT".equals(args[0]) ? Role.EXPERT : Role.DEFUSER;
        SwingUtilities.invokeLater(() -> {
            OfficeGame g = new OfficeGame(r);
            if (r == Role.DEFUSER) {
                g.showPuzzle(WireColor.GREEN, "110001101", 0, Constants.OFFICE_MAX_PRESS, Constants.OFFICE_TIME_SEC, true);
            } else {
                g.showManual(parseTable("A 124 B 236 C 789 D 368 E 357".split(" "), 0));
            }
            JFrame f = new JFrame("OfficeGame 혼자 보기 - " + r);
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            JPanel root = new JPanel(null);
            root.setBackground(UiStyle.BG);
            root.setPreferredSize(new Dimension(g.getPreferredSize().width + 48, g.getPreferredSize().height + 48));
            g.setBounds(24, 24, g.getPreferredSize().width, g.getPreferredSize().height);
            root.add(g);
            f.setContentPane(root);
            f.pack();
            f.setLocationRelativeTo(null);
            f.setVisible(true);
        });
    }
}
