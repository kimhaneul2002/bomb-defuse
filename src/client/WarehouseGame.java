package client;

import common.Protocol;
import common.Role;
import common.WireColor;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static client.LobbyGame.at;
import static client.LobbyGame.box;
import static client.LobbyGame.button;
import static client.LobbyGame.label;
import static client.LobbyGame.multiline;

/**
 * 담당: 동건
 * 하는 일: 창고 모스 화면. 해체반용(신호 램프, 단어 입력)과 전문가용(부호표 매뉴얼)
 * 주차: 13주차
 * 가운데 영역(맵 영역 + 오른쪽 정보 칸)에 들어간다. LobbyGame 과 같은 틀.
 *
 *  해체반: /puzzle WAREHOUSE 색 신호1 신호2 신호3 을 받으면 showPuzzle. 램프가 세 글자의 신호를 반복해서 깜빡인다.
 *          "단어 제출"은 /submit 단어, "방 나가기"는 /exit.
 *  전문가: /manual WAREHOUSE 글자 신호 ... (8쌍) 을 받으면 showManual. 정답은 서버만 안다.
 *
 * 혼자 보기: java -cp bin client.WarehouseGame          (해체반 화면)
 *           java -cp bin client.WarehouseGame EXPERT   (전문가 부호표)
 */
public class WarehouseGame extends JPanel {
    private static final Color CELL = new Color(0x22364C);
    static final Color LAMP_ON = new Color(0xFFD95F);

    // 깜빡임 길이 (ms)
    private static final int DOT_MS = 400;          // 짧게
    private static final int DASH_MS = 1200;        // 길게
    private static final int SYMBOL_GAP_MS = 400;   // 한 글자 안 신호 사이
    private static final int LETTER_GAP_MS = 1600;  // 글자 사이
    private static final int REPEAT_GAP_MS = 3200;  // 세 글자를 다 보여 준 뒤

    private final Role role;
    private Consumer<String> sender = msg -> System.out.println("[WarehouseGame] 보냄: " + msg);

    // 해체반
    private Lamp lamp;
    private JLabel playing;
    private JTextField wordField;
    private JLabel hint;
    private JLabel wireLabel;
    private JButton submitBtn;
    private final Timer blink;
    private final List<int[]> steps = new ArrayList<>();   // {켜짐1/꺼짐0, ms, 글자번호, 0짧게/1길게/-1쉼}
    private int step;
    private int letters;

    // 전문가
    private final JLabel[] tableChars = new JLabel[8];
    private final CodeView[] tableCodes = new CodeView[8];

    public WarehouseGame(Role role) {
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

        blink = new Timer(DOT_MS, e -> nextStep());
        blink.setRepeats(false);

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

    // ================= 해체반: 신호 램프 =================

    private void buildPuzzle(JPanel p) {
        p.add(at(label("SIGNAL / REPEATING", UiStyle.mono(Font.BOLD, 12), UiStyle.ACCENT), 20, 18, 300, 18));

        lamp = new Lamp();
        p.add(at(lamp, 20, 40, 528, 130));

        playing = label(" ", UiStyle.sans(Font.BOLD, 17), LAMP_ON);
        playing.setHorizontalAlignment(JLabel.CENTER);
        p.add(at(playing, 20, 176, 528, 26));

        JLabel guide = label("짧게 ● / 길게 ▬ · 글자 사이에는 잠깐 멈춥니다. 전문가에게 신호를 전달하세요.",
                UiStyle.sans(Font.PLAIN, 14), UiStyle.SUBTEXT);
        p.add(at(guide, 20, 208, 528, 22));

        wordField = new JTextField();
        wordField.setHorizontalAlignment(JTextField.CENTER);
        wordField.setFont(UiStyle.sans(Font.BOLD, 26));
        wordField.setBackground(CELL);
        wordField.setForeground(UiStyle.TEXT);
        wordField.setCaretColor(UiStyle.ACCENT);
        wordField.setBorder(BorderFactory.createLineBorder(UiStyle.LINE));
        wordField.addActionListener(e -> submit());
        p.add(at(wordField, 20, 240, 528, 56));

        hint = label(" ", UiStyle.sans(Font.PLAIN, 14), UiStyle.DANGER);
        p.add(at(hint, 20, 304, 528, 22));

        JButton exitBtn = button("방 나가기", UiStyle.LINE, UiStyle.TEXT);
        exitBtn.addActionListener(e -> sender.accept(Protocol.make(Protocol.EXIT)));
        p.add(at(exitBtn, 20, 350, 196, 48));

        submitBtn = button("단어 제출 →", UiStyle.ACCENT, UiStyle.BG);
        submitBtn.addActionListener(e -> submit());
        p.add(at(submitBtn, 232, 350, 316, 48));
    }

    private void buildMission(JPanel p) {
        p.add(at(label("MISSION / 02", UiStyle.mono(Font.BOLD, 12), UiStyle.ACCENT), 16, 18, UiStyle.SIDE_W - 32, 18));
        p.add(at(label("신호 해독", UiStyle.sans(Font.BOLD, 22), UiStyle.TEXT), 16, 50, UiStyle.SIDE_W - 32, 30));
        p.add(at(multiline("램프의 깜빡임을 글자 단위로 전문가에게 전달하고, 안내를 받아 세 글자 단어를 입력하세요."), 16, 92, UiStyle.SIDE_W - 32, 120));
        p.add(at(label("보상 전선", UiStyle.sans(Font.PLAIN, 13), UiStyle.SUBTEXT), 16, 230, UiStyle.SIDE_W - 32, 18));
        wireLabel = label("-", UiStyle.sans(Font.BOLD, 18), UiStyle.TEXT);
        p.add(at(wireLabel, 16, 252, UiStyle.SIDE_W - 32, 26));
        p.add(at(label("난이도", UiStyle.sans(Font.PLAIN, 13), UiStyle.SUBTEXT), 16, 320, UiStyle.SIDE_W - 32, 18));
        p.add(at(label("MEDIUM", UiStyle.mono(Font.BOLD, 24), UiStyle.ACCENT), 16, 342, UiStyle.SIDE_W - 32, 32));
    }

    /** /puzzle WAREHOUSE 색 신호1 신호2 신호3 : 입력칸을 비우고 깜빡임을 처음부터 시작한다. */
    public void showPuzzle(WireColor wire, String[] signals) {
        if (role != Role.DEFUSER) return;
        wireLabel.setText(LobbyGame.wireName(wire) + " / " + wire);
        wireLabel.setForeground(LobbyGame.wireColor(wire));
        wordField.setText("");
        wordField.setEditable(true);
        submitBtn.setEnabled(true);
        submitBtn.setText("단어 제출 →");
        submitBtn.setBackground(UiStyle.ACCENT);
        submitBtn.setForeground(UiStyle.BG);
        hint.setText(" ");

        steps.clear();
        letters = signals.length;
        for (int i = 0; i < signals.length; i++) {
            String s = signals[i];
            for (int k = 0; k < s.length(); k++) {
                boolean dash = s.charAt(k) == Protocol.DASH;
                steps.add(new int[]{1, dash ? DASH_MS : DOT_MS, i, dash ? 1 : 0});
                boolean lastInLetter = k == s.length() - 1;
                int gap = !lastInLetter ? SYMBOL_GAP_MS : (i == signals.length - 1 ? REPEAT_GAP_MS : LETTER_GAP_MS);
                steps.add(new int[]{0, gap, i, lastInLetter && i == signals.length - 1 ? -2 : -1});
            }
        }
        step = -1;
        blink.stop();
        nextStep();
        SwingUtilities.invokeLater(() -> wordField.requestFocusInWindow());
    }

    /** 깜빡임 한 칸 진행. 끝까지 가면 처음부터 다시. */
    private void nextStep() {
        if (steps.isEmpty()) return;
        step = (step + 1) % steps.size();
        int[] s = steps.get(step);
        lamp.setLetter(s[2], letters);
        lamp.setOn(s[0] == 1);
        if (s[3] == 1) playing.setText((s[2] + 1) + "번째 글자 · 긴 신호 ▬");
        else if (s[3] == 0) playing.setText((s[2] + 1) + "번째 글자 · 짧은 신호 ●");
        else if (s[3] == -2) playing.setText("— 처음부터 다시 —");
        blink.setInitialDelay(s[1]);
        blink.restart();
    }

    /** 방에서 나오면 깜빡임을 멈춘다. */
    public void stop() {
        blink.stop();
        if (lamp != null) lamp.setOn(false);
    }

    /** /clear WAREHOUSE 색 */
    public void setCleared(WireColor wire) {
        if (role != Role.DEFUSER) return;
        submitBtn.setEnabled(false);
        submitBtn.setText("해독 완료 ✓");
        submitBtn.setBackground(UiStyle.LINE);
        submitBtn.setForeground(UiStyle.ACCENT);
        wordField.setEditable(false);
        setHint("해독 성공! " + LobbyGame.wireName(wire) + " 전선을 얻었습니다. 방을 나가세요.", false);
    }

    /** /mistake 실수수 */
    public void setWrong(int mistakes) {
        if (role != Role.DEFUSER || !submitBtn.isEnabled()) return;
        wordField.setText("");
        setHint("틀렸습니다. 실수 " + mistakes + "회", true);
        wordField.requestFocusInWindow();
    }

    public void setHint(String text, boolean danger) {
        if (hint == null) return;
        hint.setText(text);
        hint.setForeground(danger ? UiStyle.DANGER : UiStyle.ACCENT);
    }

    private void submit() {
        if (!submitBtn.isEnabled()) return;
        String w = wordField.getText().replace(" ", "");
        if (w.codePointCount(0, w.length()) != 3) {
            setHint("세 글자 단어를 입력하세요.", true);
            return;
        }
        setHint(" ", false);
        sender.accept(Protocol.make(Protocol.SUBMIT, w));
    }

    /** 신호 램프 (큰 원) 와 아래 글자 진행 표시 (● ○ ○) */
    static class Lamp extends JComponent {
        private boolean on;
        private int letter, letters;

        void setOn(boolean b) {
            on = b;
            repaint();
        }

        void setLetter(int i, int n) {
            letter = i;
            letters = n;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int d = 100, x = (getWidth() - d) / 2, y = 4;
            if (on) {
                for (int r = 18; r > 0; r -= 6) {   // 빛 번짐
                    g.setColor(new Color(LAMP_ON.getRed(), LAMP_ON.getGreen(), LAMP_ON.getBlue(), 40));
                    g.fillOval(x - r, y - r, d + 2 * r, d + 2 * r);
                }
                g.setColor(LAMP_ON);
            } else {
                g.setColor(new Color(0x2A3B4E));
            }
            g.fillOval(x, y, d, d);
            g.setColor(UiStyle.LINE);
            g.drawOval(x, y, d, d);

            // 몇 번째 글자인지
            int dot = 10, gap = 14, total = letters * dot + (letters - 1) * gap, sx = (getWidth() - total) / 2;
            for (int i = 0; i < letters; i++) {
                g.setColor(i == letter ? LAMP_ON : UiStyle.LINE);
                g.fillOval(sx + i * (dot + gap), y + d + 14, dot, dot);
            }
            g.dispose();
        }
    }

    // ================= 전문가: 부호표 =================

    private void buildManual(JPanel p) {
        p.add(at(label("이번 판의 신호 부호표", UiStyle.sans(Font.BOLD, 20), UiStyle.TEXT), 20, 18, 528, 28));

        JPanel grid = new JPanel(new GridLayout(4, 2, 16, 10));
        grid.setOpaque(false);
        for (int i = 0; i < tableChars.length; i++) {
            JPanel cell = new JPanel(null);
            cell.setBackground(CELL);
            tableChars[i] = label("?", UiStyle.sans(Font.BOLD, 22), UiStyle.TEXT);
            cell.add(at(tableChars[i], 18, 8, 50, 44));
            tableCodes[i] = new CodeView();
            cell.add(at(tableCodes[i], 80, 8, 160, 44));
            grid.add(cell);
        }
        p.add(at(grid, 20, 60, 528, 270));

        p.add(at(label("해체반이 읽어 주는 신호를 글자로 바꿔 3글자 단어를 전달합니다.", UiStyle.sans(Font.PLAIN, 15), UiStyle.SUBTEXT),
                20, 350, 528, 24));
        p.add(at(label("짧게 ● · 길게 ▬", UiStyle.sans(Font.PLAIN, 14), UiStyle.SUBTEXT), 20, 378, 528, 22));
    }

    private void buildManualSide(JPanel p) {
        p.add(at(label("MANUAL / 2", UiStyle.mono(Font.BOLD, 12), UiStyle.INFO), 16, 18, UiStyle.SIDE_W - 32, 18));
        p.add(at(label("신호 해독", UiStyle.sans(Font.BOLD, 22), UiStyle.TEXT), 16, 50, UiStyle.SIDE_W - 32, 30));
        p.add(at(multiline("이번 판의 해설입니다. 해체반이 읽어 주는 신호를 듣고 글자를 안내하세요."), 16, 92, UiStyle.SIDE_W - 32, 120));
        p.add(at(label("정보 분리", UiStyle.sans(Font.PLAIN, 13), UiStyle.SUBTEXT), 16, 230, UiStyle.SIDE_W - 32, 18));
        p.add(at(label("문제는 보이지 않습니다.", UiStyle.sans(Font.BOLD, 16), UiStyle.INFO), 16, 252, UiStyle.SIDE_W - 32, 26));
        p.add(at(label("난이도", UiStyle.sans(Font.PLAIN, 13), UiStyle.SUBTEXT), 16, 320, UiStyle.SIDE_W - 32, 18));
        p.add(at(label("MEDIUM", UiStyle.mono(Font.BOLD, 24), UiStyle.ACCENT), 16, 342, UiStyle.SIDE_W - 32, 32));
    }

    /** /manual WAREHOUSE 글자 신호 ... 를 받았을 때. 받은 순서대로 채운다. */
    public void showManual(Map<String, String> table) {
        if (role != Role.EXPERT) return;
        int i = 0;
        for (Map.Entry<String, String> e : table.entrySet()) {
            if (i >= tableChars.length) break;
            tableChars[i].setText(e.getKey());
            tableCodes[i].setCode(e.getValue());
            i++;
        }
    }

    /** "/manual WAREHOUSE 서 .- 버 -.. ..." 의 값 부분(방 뒤)을 표로 읽는다. */
    public static Map<String, String> parseTable(String[] a, int from) {
        Map<String, String> t = new LinkedHashMap<>();
        for (int i = from; i + 1 < a.length; i += 2) t.put(a[i], a[i + 1]);
        return t;
    }

    /** 신호 하나를 점(●)과 막대(▬)로 그린다. */
    static class CodeView extends JComponent {
        private String code = "";

        void setCode(String c) {
            code = c == null ? "" : c;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(LAMP_ON);
            int x = 0, cy = getHeight() / 2;
            for (char c : code.toCharArray()) {
                if (c == Protocol.DASH) {
                    g.fillRoundRect(x, cy - 5, 30, 10, 6, 6);
                    x += 30 + 10;
                } else {
                    g.fillOval(x, cy - 7, 14, 14);
                    x += 14 + 10;
                }
            }
            g.dispose();
        }
    }

    // ================= 혼자 보기 (서버 없이) =================

    public static void main(String[] args) {
        Role r = args.length > 0 && "EXPERT".equals(args[0]) ? Role.EXPERT : Role.DEFUSER;
        SwingUtilities.invokeLater(() -> {
            WarehouseGame g = new WarehouseGame(r);
            if (r == Role.DEFUSER) {
                g.showPuzzle(WireColor.BLUE, new String[]{".-", "-..", "..-"});
            } else {
                g.showManual(parseTable("서 .- 버 -.. 실 ..- 금 -- 고 -. 문 .. 전 .-. 화 --.".split(" "), 0));
            }
            JFrame f = new JFrame("WarehouseGame 혼자 보기 - " + r);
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
