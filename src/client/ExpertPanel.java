package client;

import common.Constants;
import common.Protocol;
import common.WireColor;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 담당: 동건
 * 하는 일: 전문가 화면 틀: 탭 "매뉴얼 | 관제", 폭탄과 전선 자르기. 관제 탭 안에 HallPanel(전체 맵 모드)과 CctvPanel을 끼워 넣는다.
 * 주차: 12~13주차
 *
 *  - 관제 탭: HallPanel(EXPERT) (하늘). CCTV 목록과 끄기 버튼(CctvPanel)은 HallPanel(EXPERT)이 오른쪽 칸에 넣어 둔다.
 *  - 매뉴얼 탭: 해체반이 들어간 방의 매뉴얼. /manual 방 이 오면 GameClient 가 그 방 화면을 setManual 로 바꿔 끼운다
 *    (로비 LobbyGame, 창고 WarehouseGame, 사무실 OfficeGame 의 EXPERT 화면).
 *    해체반이 방에 있을 때만 누를 수 있다. 방에 들어가면 매뉴얼 탭으로, 나오면 관제 탭으로 바뀐다.
 *  - 폭탄 탭: 전선을 다 모으면 열린다. 전선 6개 중 모은 색만 자른다 (/cut 색).
 *  - 창 크기를 고정하려고 탭 줄은 항상 보이고, 쓸 수 없는 탭은 흐리게 막아 둔다.
 */
public class ExpertPanel extends JPanel {
    public static final int TAB_H = 28;

    public enum Tab { MANUAL, CONTROL, BOMB }

    private final CardLayout cards = new CardLayout();
    private final JPanel body = new JPanel(cards);
    private final JPanel manualHolder = new JPanel(new BorderLayout());
    private final Map<Tab, JButton> tabs = new EnumMap<>(Tab.class);
    private final BombView bomb = new BombView();
    private Tab shown = Tab.CONTROL;

    /** 탭이 바뀔 때 (GameClient 가 제목줄을 고친다) */
    private Runnable onTabChange = () -> {};

    public ExpertPanel(HallPanel hall) {
        setLayout(new BorderLayout());
        setBackground(UiStyle.BG);
        setPreferredSize(new Dimension(UiStyle.MAP_AREA_W + UiStyle.GAP + UiStyle.SIDE_W, UiStyle.MAP_AREA_H + TAB_H));

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        bar.setOpaque(false);
        bar.setPreferredSize(new Dimension(UiStyle.MAP_AREA_W, TAB_H));
        String[] names = {"매뉴얼", "관제", "폭탄"};
        for (Tab t : Tab.values()) {
            JButton b = tab(names[t.ordinal()]);
            b.addActionListener(e -> select(t));
            tabs.put(t, b);
            bar.add(b);
        }

        manualHolder.setOpaque(false);
        body.setOpaque(false);
        body.add(manualHolder, Tab.MANUAL.name());
        body.add(hall, Tab.CONTROL.name());
        body.add(bomb, Tab.BOMB.name());

        add(bar, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
        newGame();
    }

    public void setOnTabChange(Runnable r) {
        onTabChange = r;
    }

    /** 전선 자르기를 서버로 보낼 통로 */
    public void setSender(Consumer<String> sender) {
        bomb.sender = sender;
    }

    /** 새 판 (또는 들켜서 처음으로): 매뉴얼과 폭탄을 닫고 관제 탭으로 */
    public void newGame() {
        bomb.reset();
        tabs.get(Tab.BOMB).setEnabled(false);
        setManual(null);
    }

    /** 해체반이 방에 들어가 매뉴얼이 생겼을 때 (null 이면 복도로 나옴). 매뉴얼이 있으면 그 탭을 연다. */
    public void setManual(JComponent manual) {
        manualHolder.removeAll();
        if (manual != null) manualHolder.add(manual, BorderLayout.CENTER);
        manualHolder.revalidate();
        manualHolder.repaint();
        tabs.get(Tab.MANUAL).setEnabled(manual != null);
        if (manual != null) select(Tab.MANUAL);
        else if (shown == Tab.MANUAL || !tabs.get(shown).isEnabled()) select(Tab.CONTROL);
        else select(shown);
    }

    /** 모은 전선이 바뀌었을 때. 다 모으면 폭탄 탭을 열고 그 탭으로 간다. */
    public void setCollected(Map<?, WireColor> wires) {
        bomb.setCollectedCount(wires.size());
        boolean ready = wires.size() >= Constants.WIRES_TO_COLLECT;
        boolean was = tabs.get(Tab.BOMB).isEnabled();
        tabs.get(Tab.BOMB).setEnabled(ready);
        if (ready && !was && shown != Tab.MANUAL) select(Tab.BOMB);
        if (!ready && shown == Tab.BOMB) select(Tab.CONTROL);
    }

    /** /cut 색 ok|bad */
    public void onCut(WireColor c, boolean ok) {
        bomb.onCut(c, ok);
    }

    public void setMistakes(int n) {
        bomb.setMistakes(n);
    }

    public Tab getShown() {
        return shown;
    }

    private void select(Tab t) {
        if (!tabs.get(t).isEnabled()) return;
        shown = t;
        cards.show(body, t.name());
        for (Map.Entry<Tab, JButton> e : tabs.entrySet()) style(e.getValue(), e.getKey() == t);
        onTabChange.run();
    }

    private static JButton tab(String text) {
        JButton b = new JButton(text);
        b.setFont(UiStyle.sans(Font.BOLD, 15));
        b.setFocusPainted(false);
        b.setContentAreaFilled(false);
        b.setPreferredSize(new Dimension(80, TAB_H));
        return b;
    }

    private static void style(JButton b, boolean selected) {
        b.setForeground(selected ? UiStyle.ACCENT : UiStyle.SUBTEXT);
        b.setBorder(BorderFactory.createMatteBorder(0, 0, 3, 0, selected ? UiStyle.ACCENT : UiStyle.BG));
    }

    // ================= 폭탄 (10 최종 폭탄 해체) =================

    /** 전선 6개와 자르기 버튼. 판정은 서버가 하고, 여기는 /cut 결과대로 그리기만 한다. */
    static class BombView extends JPanel {
        private static final int ROW_H = 44;
        Consumer<String> sender = msg -> System.out.println("[ExpertPanel] 보냄: " + msg);

        private final Map<WireColor, WireLine> lines = new EnumMap<>(WireColor.class);
        private final Map<WireColor, JButton> buttons = new EnumMap<>(WireColor.class);
        private final JLabel okLabel = new JLabel();
        private final JLabel mistakeLabel = new JLabel();
        private int okCount;
        private int collectedCount;

        BombView() {
            setLayout(null);
            setBackground(UiStyle.PANEL);
            setBorder(BorderFactory.createLineBorder(UiStyle.LINE));

            add(at(label("수집한 세 가지 색만 자르세요.", UiStyle.sans(Font.BOLD, 20), UiStyle.TEXT), 20, 12, 600, 28));
            add(at(label("절단 순서는 상관없습니다. 다른 색을 자르면 실수 +1", UiStyle.sans(Font.PLAIN, 14), UiStyle.SUBTEXT), 20, 40, 600, 20));

            int y = 70;
            for (WireColor c : WireColor.values()) {
                JLabel name = label(LobbyGame.wireName(c), UiStyle.sans(Font.BOLD, 16), LobbyGame.wireColor(c));
                add(at(name, 20, y, 70, ROW_H - 8));
                WireLine line = new WireLine(LobbyGame.wireColor(c));
                lines.put(c, line);
                add(at(line, 90, y, UiStyle.CENTER_W - 20 - 150 - 16 - 90, ROW_H - 8));
                JButton b = new FlatButton("");
                b.setFont(UiStyle.sans(Font.BOLD, 15));
                b.setFocusPainted(false);
                b.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 14));
                b.setHorizontalAlignment(JButton.LEFT);
                b.addActionListener(e -> sender.accept(Protocol.make(Protocol.CUT, c)));
                buttons.put(c, b);
                add(at(b, UiStyle.CENTER_W - 20 - 150, y, 150, ROW_H - 8));
                y += ROW_H;
            }
            okLabel.setFont(UiStyle.sans(Font.BOLD, 16));
            okLabel.setForeground(UiStyle.ACCENT);
            add(at(okLabel, 20, 344 + 30, 400, 26));
            mistakeLabel.setFont(UiStyle.sans(Font.PLAIN, 14));
            add(at(mistakeLabel, UiStyle.CENTER_W - 20 - 160, 344 + 30, 160, 26));
            reset();
        }

        void reset() {
            okCount = 0;
            for (WireColor c : WireColor.values()) {
                lines.get(c).cut = false;
                lines.get(c).repaint();
                JButton b = buttons.get(c);
                b.setEnabled(true);
                b.setText("자르기");
                b.setBackground(UiStyle.ACCENT);
                b.setForeground(UiStyle.BG);
            }
            updateOk();
            setMistakes(0);
        }

        void setCollectedCount(int n) {
            collectedCount = n;
            updateOk();
        }

        void onCut(WireColor c, boolean ok) {
            lines.get(c).cut = true;
            lines.get(c).repaint();
            JButton b = buttons.get(c);
            b.setEnabled(false);
            b.setText(ok ? "절단 완료 ✓" : "잘못 자름 ✗");
            b.setBackground(ok ? UiStyle.LINE : new Color(0x4A2730));
            b.setForeground(ok ? UiStyle.ACCENT : UiStyle.DANGER);
            if (ok) okCount++;
            updateOk();
        }

        void setMistakes(int n) {
            mistakeLabel.setText("실수 " + n + " / " + Constants.MAX_MISTAKES);
            mistakeLabel.setForeground(n > 0 ? UiStyle.DANGER : UiStyle.SUBTEXT);
        }

        private void updateOk() {
            okLabel.setText("올바른 전선 " + okCount + " / " + Math.max(collectedCount, Constants.WIRES_TO_COLLECT));
        }
    }

    /** 전선 한 가닥. 자르면 가운데가 끊긴다. */
    static class WireLine extends JComponent {
        private final Color color;
        boolean cut;

        WireLine(Color color) {
            this.color = color;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(color);
            g.setStroke(new BasicStroke(6, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int y = getHeight() / 2, w = getWidth() - 6;
            if (cut) {
                g.drawLine(3, y, w / 2 - 14, y);
                g.drawLine(w / 2 + 14, y, w, y);
            } else {
                g.drawLine(3, y, w, y);
            }
            g.dispose();
        }
    }

    private static <T extends JComponent> T at(T c, int x, int y, int w, int h) {
        c.setBounds(x, y, w, h);
        return c;
    }

    private static JLabel label(String text, Font f, Color c) {
        JLabel l = new JLabel(text);
        l.setFont(f);
        l.setForeground(c);
        return l;
    }
}
