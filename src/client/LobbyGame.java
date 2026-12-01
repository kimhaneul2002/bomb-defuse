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
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 담당: 동건
 * 하는 일: 로비 금고 화면. 해체반용(기호 4개, 숫자 입력)과 전문가용(변환표 매뉴얼) 둘 다
 * 주차: 12주차
 * 가운데 영역(맵 영역 UiStyle.MAP_AREA_W x MAP_AREA_H + 오른쪽 정보 칸 UiStyle.SIDE_W)에 들어간다.
 *
 *  해체반: /puzzle LOBBY 색 기호4개 를 받으면 showPuzzle. "금고 열기"는 /submit 숫자4자리, "방 나가기"는 /exit.
 *  전문가: /manual LOBBY 기호 숫자 ... 를 받으면 showManual. 정답은 서버만 안다.
 *
 * 혼자 보기: java -cp out client.LobbyGame          (해체반 화면)
 *           java -cp out client.LobbyGame EXPERT   (전문가 매뉴얼)
 */
public class LobbyGame extends JPanel {
    private static final int LEN = 4;                     // 금고 숫자 자릿수
    private static final Color CELL = new Color(0x22364C); // 기호 칸, 숫자 칸 배경

    private final Role role;
    private Consumer<String> sender = msg -> System.out.println("[LobbyGame] 보냄: " + msg);

    // 해체반
    private final SymbolView[] symbolViews = new SymbolView[LEN];
    private final JTextField[] digits = new JTextField[LEN];
    private JLabel hint;
    private JLabel wireLabel;
    private JButton openBtn;

    // 전문가
    private final SymbolView[] tableSymbols = new SymbolView[Protocol.LOBBY_SYMBOLS.length];
    private final JLabel[] tableDigits = new JLabel[Protocol.LOBBY_SYMBOLS.length];

    public LobbyGame(Role role) {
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

        if (role == Role.DEFUSER) {
            buildPuzzle(main);
            buildMission(side);
        } else {
            buildManual(main);
            buildManualSide(side);
        }
    }

    /** 서버로 보낼 통로 (GameClient::send) */
    public void setSender(Consumer<String> sender) {
        this.sender = sender;
    }

    // ================= 해체반: 문제 =================

    private void buildPuzzle(JPanel p) {
        p.add(at(label("SAFE / SYMBOL INPUT", UiStyle.mono(Font.BOLD, 12), UiStyle.ACCENT), 20, 18, 300, 18));

        JPanel row = new JPanel(new GridLayout(1, LEN, 16, 0));
        row.setOpaque(false);
        for (int i = 0; i < LEN; i++) {
            JPanel cell = new JPanel(null);
            cell.setBackground(CELL);
            symbolViews[i] = new SymbolView(null, 44);
            cell.add(at(symbolViews[i], 0, 10, 116, 64));
            JLabel no = label(String.format("%02d", i + 1), UiStyle.mono(Font.PLAIN, 12), UiStyle.SUBTEXT);
            no.setHorizontalAlignment(JLabel.CENTER);
            cell.add(at(no, 0, 80, 116, 16));
            row.add(cell);
        }
        p.add(at(row, 20, 50, 528, 108));

        p.add(at(label("전문가가 알려 준 숫자 4자리를 입력하세요.", UiStyle.sans(Font.PLAIN, 16), UiStyle.TEXT), 20, 172, 528, 24));

        JPanel inputs = new JPanel(new GridLayout(1, LEN, 16, 0));
        inputs.setOpaque(false);
        for (int i = 0; i < LEN; i++) {
            digits[i] = digitField(i);
            inputs.add(digits[i]);
        }
        p.add(at(inputs, 20, 206, 528, 64));

        hint = label(" ", UiStyle.sans(Font.PLAIN, 14), UiStyle.DANGER);
        p.add(at(hint, 20, 280, 528, 22));

        JButton exitBtn = button("방 나가기", UiStyle.LINE, UiStyle.TEXT);
        exitBtn.addActionListener(e -> sender.accept(Protocol.make(Protocol.EXIT)));
        p.add(at(exitBtn, 20, 350, 196, 48));

        openBtn = button("금고 열기 →", UiStyle.ACCENT, UiStyle.BG);
        openBtn.addActionListener(e -> submit());
        p.add(at(openBtn, 232, 350, 316, 48));
    }

    private void buildMission(JPanel p) {
        p.add(at(label("MISSION / 01", UiStyle.mono(Font.BOLD, 12), UiStyle.ACCENT), 16, 18, UiStyle.SIDE_W - 32, 18));
        p.add(at(label("기호 변환", UiStyle.sans(Font.BOLD, 22), UiStyle.TEXT), 16, 50, UiStyle.SIDE_W - 32, 30));
        p.add(at(multiline("화면에 보이는 기호를 전문가에게 전달하고, 안내를 받아 숫자를 입력하세요."), 16, 92, UiStyle.SIDE_W - 32, 120));
        p.add(at(label("보상 전선", UiStyle.sans(Font.PLAIN, 13), UiStyle.SUBTEXT), 16, 230, UiStyle.SIDE_W - 32, 18));
        wireLabel = label("-", UiStyle.sans(Font.BOLD, 18), UiStyle.TEXT);
        p.add(at(wireLabel, 16, 252, UiStyle.SIDE_W - 32, 26));
        p.add(at(label("난이도", UiStyle.sans(Font.PLAIN, 13), UiStyle.SUBTEXT), 16, 320, UiStyle.SIDE_W - 32, 18));
        p.add(at(label("LOW", UiStyle.mono(Font.BOLD, 24), UiStyle.ACCENT), 16, 342, UiStyle.SIDE_W - 32, 32));
    }

    /** /puzzle LOBBY 색 기호1 기호2 기호3 기호4 를 받았을 때. 입력칸을 비우고 첫 칸에 커서를 둔다. */
    public void showPuzzle(WireColor wire, String[] symbols) {
        if (role != Role.DEFUSER) return;
        for (int i = 0; i < LEN; i++) {
            symbolViews[i].setSymbol(i < symbols.length ? symbols[i] : null);
            digits[i].setText("");
            digits[i].setEditable(true);
        }
        wireLabel.setText(wireName(wire) + " / " + wire);
        wireLabel.setForeground(wireColor(wire));
        hint.setText(" ");
        openBtn.setEnabled(true);
        openBtn.setText("금고 열기 →");
        openBtn.setBackground(UiStyle.ACCENT);
        SwingUtilities.invokeLater(() -> digits[0].requestFocusInWindow());
    }

    /** /clear LOBBY 색 : 금고가 열렸다. 다시 낼 수 없게 막는다. */
    public void setCleared(WireColor wire) {
        if (role != Role.DEFUSER) return;
        openBtn.setEnabled(false);
        openBtn.setText("금고 열림 ✓");
        openBtn.setBackground(UiStyle.LINE);
        for (JTextField d : digits) d.setEditable(false);
        setHint("금고가 열렸습니다! " + wireName(wire) + " 전선을 얻었습니다. 방을 나가세요.", false);
    }

    /** /mistake 실수수 : 틀렸다. 입력칸을 비우고 다시 입력하게 한다. */
    public void setWrong(int mistakes) {
        if (role != Role.DEFUSER || !openBtn.isEnabled()) return;
        for (JTextField d : digits) d.setText("");
        setHint("틀렸습니다. 실수 " + mistakes + "회", true);
        digits[0].requestFocusInWindow();
    }

    /** 입력칸 아래 안내 (오답, 클리어 등) */
    public void setHint(String text, boolean danger) {
        if (hint == null) return;
        hint.setText(text);
        hint.setForeground(danger ? UiStyle.DANGER : UiStyle.ACCENT);
    }

    private void submit() {
        StringBuilder sb = new StringBuilder();
        for (JTextField d : digits) sb.append(d.getText());
        if (sb.length() != LEN) {
            setHint("숫자 4자리를 모두 입력하세요.", true);
            return;
        }
        setHint(" ", false);
        sender.accept(Protocol.make(Protocol.SUBMIT, sb));
    }

    /** 숫자 한 자리 칸. 숫자를 치면 다음 칸으로, 빈 칸에서 지우기를 누르면 앞 칸으로, Enter는 제출. */
    private JTextField digitField(int i) {
        JTextField t = new JTextField();
        t.setHorizontalAlignment(JTextField.CENTER);
        t.setFont(UiStyle.mono(Font.BOLD, 30));
        t.setBackground(CELL);
        t.setForeground(UiStyle.TEXT);
        t.setCaretColor(UiStyle.ACCENT);
        t.setBorder(BorderFactory.createLineBorder(UiStyle.LINE));
        ((AbstractDocument) t.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override
            public void insertString(FilterBypass fb, int off, String s, AttributeSet a) throws BadLocationException {
                replace(fb, off, 0, s, a);
            }

            @Override
            public void replace(FilterBypass fb, int off, int len, String s, AttributeSet a) throws BadLocationException {
                if (s == null || s.isEmpty()) {
                    super.replace(fb, off, len, s, a);
                    return;
                }
                char c = s.charAt(s.length() - 1);
                if (!Character.isDigit(c)) return;
                fb.replace(0, fb.getDocument().getLength(), String.valueOf(c), a);   // 한 칸에 한 자리
                if (i + 1 < LEN) SwingUtilities.invokeLater(() -> digits[i + 1].requestFocusInWindow());
            }
        });
        t.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) submit();
                else if (e.getKeyCode() == KeyEvent.VK_BACK_SPACE && t.getText().isEmpty() && i > 0) {
                    digits[i - 1].setText("");
                    digits[i - 1].requestFocusInWindow();
                } else if (e.getKeyCode() == KeyEvent.VK_LEFT && i > 0) digits[i - 1].requestFocusInWindow();
                else if (e.getKeyCode() == KeyEvent.VK_RIGHT && i + 1 < LEN) digits[i + 1].requestFocusInWindow();
            }
        });
        return t;
    }

    // ================= 전문가: 매뉴얼 =================

    private void buildManual(JPanel p) {
        p.add(at(label("기호 → 숫자 변환표", UiStyle.sans(Font.BOLD, 20), UiStyle.TEXT), 20, 18, 528, 28));

        JPanel grid = new JPanel(new GridLayout(3, 2, 16, 12));
        grid.setOpaque(false);
        for (int i = 0; i < tableSymbols.length; i++) {
            JPanel cell = new JPanel(null);
            cell.setBackground(CELL);
            tableSymbols[i] = new SymbolView(null, 30);
            cell.add(at(tableSymbols[i], 12, 12, 60, 54));
            tableDigits[i] = label("= ?", UiStyle.mono(Font.BOLD, 26), UiStyle.ACCENT);
            cell.add(at(tableDigits[i], 120, 12, 120, 54));
            grid.add(cell);
        }
        p.add(at(grid, 20, 62, 528, 264));

        p.add(at(label("해체반이 읽는 순서대로 숫자를 전달하세요.", UiStyle.sans(Font.PLAIN, 16), UiStyle.SUBTEXT), 20, 350, 528, 24));
    }

    private void buildManualSide(JPanel p) {
        p.add(at(label("MANUAL / 1", UiStyle.mono(Font.BOLD, 12), UiStyle.INFO), 16, 18, UiStyle.SIDE_W - 32, 18));
        p.add(at(label("기호 변환", UiStyle.sans(Font.BOLD, 22), UiStyle.TEXT), 16, 50, UiStyle.SIDE_W - 32, 30));
        p.add(at(multiline("이번 판의 해설입니다. 해체반이 읽어 주는 기호를 듣고 숫자를 안내하세요."), 16, 92, UiStyle.SIDE_W - 32, 120));
        p.add(at(label("정보 분리", UiStyle.sans(Font.PLAIN, 13), UiStyle.SUBTEXT), 16, 230, UiStyle.SIDE_W - 32, 18));
        p.add(at(label("문제는 보이지 않습니다.", UiStyle.sans(Font.BOLD, 16), UiStyle.INFO), 16, 252, UiStyle.SIDE_W - 32, 26));
        p.add(at(label("난이도", UiStyle.sans(Font.PLAIN, 13), UiStyle.SUBTEXT), 16, 320, UiStyle.SIDE_W - 32, 18));
        p.add(at(label("LOW", UiStyle.mono(Font.BOLD, 24), UiStyle.ACCENT), 16, 342, UiStyle.SIDE_W - 32, 32));
    }

    /** /manual LOBBY 기호 숫자 ... 를 받았을 때. 표는 받은 순서대로 채운다. */
    public void showManual(Map<String, Integer> table) {
        if (role != Role.EXPERT) return;
        int i = 0;
        for (Map.Entry<String, Integer> e : table.entrySet()) {
            if (i >= tableSymbols.length) break;
            tableSymbols[i].setSymbol(e.getKey());
            tableDigits[i].setText("= " + e.getValue());
            i++;
        }
    }

    /** "/manual LOBBY TRIANGLE 3 CIRCLE 7 ..." 의 값 부분(방 뒤)을 표로 읽는다. */
    public static Map<String, Integer> parseTable(String[] a, int from) {
        Map<String, Integer> t = new LinkedHashMap<>();
        for (int i = from; i + 1 < a.length; i += 2) t.put(a[i], Integer.parseInt(a[i + 1]));
        return t;
    }

    // ================= 기호 그리기 (이미지 없이 도형으로) =================

    /** 기호 하나. 이름은 Protocol.LOBBY_SYMBOLS 중 하나. 모르는 이름이면 글자로 쓴다. */
    static class SymbolView extends JComponent {
        private String symbol;
        private final int size;

        SymbolView(String symbol, int size) {
            this.symbol = symbol;
            this.size = size;
        }

        void setSymbol(String s) {
            symbol = s;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            if (symbol == null) return;
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(UiStyle.ACCENT);
            g.setStroke(new BasicStroke(2.5f));
            int s = size, x = (getWidth() - s) / 2, y = (getHeight() - s) / 2, cx = x + s / 2, cy = y + s / 2;
            switch (symbol) {
                case "TRIANGLE":
                    g.drawPolygon(new int[]{cx, x + s, x}, new int[]{y, y + s, y + s}, 3);
                    break;
                case "CIRCLE":
                    g.drawOval(x, y, s, s);
                    break;
                case "SQUARE":
                    g.drawRect(x + 3, y + 3, s - 6, s - 6);
                    break;
                case "DIAMOND":
                    g.drawPolygon(new int[]{cx, x + s, cx, x}, new int[]{y, cy, y + s, cy}, 4);
                    break;
                case "STAR": {
                    Polygon star = new Polygon();
                    for (int k = 0; k < 10; k++) {
                        double r = (k % 2 == 0 ? s / 2.0 : s / 5.0);
                        double ang = Math.PI / 2 + k * Math.PI / 5;
                        star.addPoint((int) Math.round(cx + r * Math.cos(ang)), (int) Math.round(cy - r * Math.sin(ang)));
                    }
                    g.fillPolygon(star);
                    break;
                }
                case "PLUS":
                    g.drawLine(cx, y, cx, y + s);
                    g.drawLine(x, cy, x + s, cy);
                    break;
                default:
                    g.setFont(UiStyle.mono(Font.BOLD, 12));
                    g.drawString(symbol, 4, getHeight() / 2);
            }
            g.dispose();
        }
    }

    // ================= 작은 도우미 =================

    static String wireName(WireColor c) {
        switch (c) {
            case RED:    return "빨강";
            case BLUE:   return "파랑";
            case YELLOW: return "노랑";
            case GREEN:  return "초록";
            case PURPLE: return "보라";
            default:     return "흰색";
        }
    }

    static Color wireColor(WireColor c) {
        switch (c) {
            case RED:    return UiStyle.DANGER;
            case BLUE:   return UiStyle.INFO;
            case YELLOW: return new Color(0xFFD95F);
            case GREEN:  return new Color(0x6FE08A);
            case PURPLE: return new Color(0xC59BFF);
            default:     return UiStyle.TEXT;
        }
    }

    static JPanel box() {
        JPanel p = new JPanel(null);
        p.setBackground(UiStyle.PANEL);
        p.setBorder(BorderFactory.createLineBorder(UiStyle.LINE));
        return p;
    }

    static <T extends JComponent> T at(T c, int x, int y, int w, int h) {
        c.setBounds(x, y, w, h);
        return c;
    }

    static JLabel label(String text, Font f, Color c) {
        JLabel l = new JLabel(text);
        l.setFont(f);
        l.setForeground(c);
        return l;
    }

    static JLabel multiline(String text) {
        JLabel l = label("<html>" + text + "</html>", UiStyle.sans(Font.PLAIN, 15), UiStyle.SUBTEXT);
        l.setVerticalAlignment(JLabel.TOP);
        return l;
    }

    /** 배경을 직접 칠하는 버튼 (하늘 FlatButton). 맥 기본 버튼은 배경색을 무시해서 글자가 안 보인다. */
    static JButton button(String text, Color bg, Color fg) {
        JButton b = new FlatButton(text);
        b.setFont(UiStyle.sans(Font.BOLD, 16));
        b.setBackground(bg);
        b.setForeground(fg);
        return b;
    }

    // ================= 혼자 보기 (서버 없이) =================

    public static void main(String[] args) {
        Role r = args.length > 0 && "EXPERT".equals(args[0]) ? Role.EXPERT : Role.DEFUSER;
        SwingUtilities.invokeLater(() -> {
            LobbyGame g = new LobbyGame(r);
            if (r == Role.DEFUSER) {
                g.showPuzzle(WireColor.RED, new String[]{"TRIANGLE", "CIRCLE", "SQUARE", "DIAMOND"});
            } else {
                g.showManual(parseTable(("TRIANGLE 3 CIRCLE 7 SQUARE 1 DIAMOND 5 STAR 9 PLUS 2").split(" "), 0));
            }
            JFrame f = new JFrame("LobbyGame 혼자 보기 - " + r);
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
