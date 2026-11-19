package client;

import common.Constants;
import common.MapData;
import common.Protocol;
import common.Role;
import common.Room;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;

/**
 * 담당: 하늘
 * 하는 일: 복도 맵(가운데 840x430 영역: 맵 568x430 + 오른쪽 칸 248x430), 키 입력, 해체반 시야(마름모, 5칸).
 *          EXPERT로 만들면 시야 제한 없이 전체 맵(경비, CCTV 위치 포함)을 보여 준다.
 * 주차: 11주차(맵, 이동, 방 입장), 12주차(문 잠금, 경비, 들킴, 보안실), 13주차(시야 5칸, CCTV, 이미지)
 * 타일은 UiStyle.TILE(24px). 처음에는 서버 없이 혼자 띄워서 색 사각형으로 확인한다.
 * 동건의 GameClient(해체반 복도 카드)와 ExpertPanel(관제 탭)이 new HallPanel(역할)로 만든다. 생성자 모양은 바꾸지 않는다.
 *
 * 화면은 서버가 보낸 값(/pos /enter /exit /locked /guard /caught)대로만 그린다.
 * 키를 누르면 서버에 /move 를 보낼 뿐이다. 혼자 테스트(main)할 때는 sender 가 없어서 화면 안에서 바로 움직인다.
 */
public class HallPanel extends JPanel {
    private static final int T = UiStyle.TILE;
    private static final int MAP_PX_W = Constants.MAP_W * T;   // 528
    private static final int MAP_PX_H = Constants.MAP_H * T;   // 384
    // 맵 영역(568x430) 가운데에 맵을 놓는다
    private static final int OX = (UiStyle.MAP_AREA_W - MAP_PX_W) / 2;
    private static final int OY = (UiStyle.MAP_AREA_H - MAP_PX_H) / 2;
    private static final int SIDE_X = UiStyle.MAP_AREA_W + UiStyle.GAP;
    private static final int CAUGHT_SHOW_MS = 2500;   // "들켰습니다" 보이는 시간

    private final Role role;
    private Consumer<String> sender;          // 서버로 보내기 (없으면 혼자 테스트 모드)
    private Runnable chatFocus;               // Enter 를 누르면 채팅 입력칸으로
    private final SecurityPanel security;     // 보안실 화면 (해체반만, 맵 자리에 띄움)

    // 서버가 보내 준 값 (EDT에서만 읽고 쓴다)
    private int dx = MapData.START_X, dy = MapData.START_Y;   // 해체반 위치
    private Room inRoom = null;                               // 들어가 있는 방
    private boolean locked = true;                            // 로비, 창고, 사무실 문 잠김
    private int gx = -1, gy = -1, gdir = 1;                   // 경비 (아직 안 받았으면 -1)
    private boolean caughtShow = false;                       // 들킴 안내를 보이는 중
    private int cx = -1, cy = -1;                             // 들킨 자리 (안내하는 동안 표시)
    private final Timer caughtTimer;

    public HallPanel(Role role) {
        this.role = role;
        setLayout(null);   // 보안실 화면을 맵 자리에 직접 놓는다
        setPreferredSize(new Dimension(UiStyle.MAP_AREA_W + UiStyle.GAP + UiStyle.SIDE_W, UiStyle.MAP_AREA_H));
        setBackground(UiStyle.BG);
        setFocusable(true);

        security = new SecurityPanel(() -> send(Protocol.make(Protocol.EXIT)));
        security.setBounds(0, 0, UiStyle.MAP_AREA_W, UiStyle.MAP_AREA_H);
        security.setVisible(false);
        add(security);

        caughtTimer = new Timer(CAUGHT_SHOW_MS, e -> {
            caughtShow = false;
            repaint();
        });
        caughtTimer.setRepeats(false);

        // 키는 둘 다 받는다 (Enter 채팅은 둘 다, 이동은 해체반만)
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) { onKey(e.getKeyCode()); }
        });
        // 다른 곳을 누른 뒤에는 맵을 한 번 누르면 다시 키로 움직인다
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) { requestFocusInWindow(); }
        });
    }

    // ================= 밖에서 부르는 메서드 (ListenNetwork, EDT) =================

    /** 서버로 보낼 통로. ListenNetwork가 넣어 준다. */
    public void setSender(Consumer<String> sender) { this.sender = sender; }

    /** Enter 키를 눌렀을 때 채팅 입력칸으로 옮겨 가는 동작. ListenNetwork가 넣어 준다. */
    public void setChatFocus(Runnable chatFocus) { this.chatFocus = chatFocus; }

    /** /pos x y */
    public void setDefuser(int x, int y) {
        dx = x;
        dy = y;
        repaint();
    }

    /** /enter 방 이면 그 방, /exit 이면 null */
    public void setRoom(Room room) {
        inRoom = room;
        security.setVisible(role == Role.DEFUSER && room == Room.SECURITY);
        repaint();
        if (room == null) requestFocusInWindow();
    }

    public Room getRoom() { return inRoom; }

    /** /locked on|off */
    public void setLocked(boolean on) {
        locked = on;
        repaint();
    }

    /** /guard x y 방향 */
    public void setGuard(int x, int y, int dir) {
        gx = x;
        gy = y;
        gdir = dir;
        repaint();
    }

    /** /caught : 들킴 안내를 잠깐 보여 준다. 위치와 잠금은 뒤따라 오는 /pos, /locked 가 바꾼다. */
    public void showCaught() {
        cx = dx;   // /pos 18 14 가 오기 전 마지막 위치 = 들킨 자리
        cy = dy;
        setRoom(null);
        caughtShow = true;
        caughtTimer.restart();
        repaint();
    }

    // ================= 키 입력 =================

    private void onKey(int key) {
        if (key == KeyEvent.VK_ENTER) {
            if (chatFocus != null) chatFocus.run();
            return;
        }
        if (role != Role.DEFUSER) return;
        if (inRoom != null) {
            // 임시: 방 화면(동건 12주차)이 붙기 전까지 Q로 나온다. 보안실은 나가기 버튼도 있다.
            if (key == KeyEvent.VK_Q) send(Protocol.make(Protocol.EXIT));
            return;
        }
        int nx = dx, ny = dy;
        switch (key) {
            case KeyEvent.VK_UP:    ny--; break;
            case KeyEvent.VK_DOWN:  ny++; break;
            case KeyEvent.VK_LEFT:  nx--; break;
            case KeyEvent.VK_RIGHT: nx++; break;
            case KeyEvent.VK_E: {
                Room r = MapData.doorAt(dx, dy);
                if (r != null && r != Room.SERVER) send(Protocol.make(Protocol.ENTER, r));
                return;
            }
            default: return;
        }
        if (!MapData.isWalkable(nx, ny)) return;   // 벽이면 보내지도 않는다 (최종 판정은 서버)
        send(Protocol.make(Protocol.MOVE, nx, ny));
    }

    private void send(String msg) {
        if (sender != null) {
            sender.accept(msg);
            return;
        }
        // 혼자 테스트 모드: 서버가 할 일을 흉내 낸다
        Protocol.Message m = Protocol.parse(msg);
        if (Protocol.MOVE.equals(m.cmd)) {
            String[] a = m.args();
            setDefuser(Integer.parseInt(a[0]), Integer.parseInt(a[1]));
        } else if (Protocol.ENTER.equals(m.cmd)) {
            Room r = Room.valueOf(m.rest);
            if (r == Room.SECURITY) setLocked(false);
            if (r == Room.SECURITY || !locked) setRoom(r);
        } else if (Protocol.EXIT.equals(m.cmd)) {
            setRoom(null);
        }
        requestFocusInWindow();
    }

    // ================= 그리기 =================

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // 맵 영역 배경
        g.setColor(UiStyle.PANEL);
        g.fillRect(0, 0, UiStyle.MAP_AREA_W, UiStyle.MAP_AREA_H);

        drawTiles(g);
        drawBlocks(g);
        drawGuard(g);
        drawDefuser(g);
        // 13주차: 해체반 시야(마름모 5칸) 밖을 어둡게, CCTV

        g.setFont(UiStyle.mono(Font.PLAIN, 11));
        g.setColor(UiStyle.SUBTEXT);
        g.drawString("B1 / CORRIDOR   8 LANES", OX, OY + MAP_PX_H + 16);

        // 해체반이 보안실 말고 다른 방에 있을 때 (방 화면은 동건 12주차)
        if (role == Role.DEFUSER && inRoom != null && inRoom != Room.SECURITY) drawInRoom(g);
        if (caughtShow) drawCaught(g);
        drawSide(g);
    }

    private static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
    }

    /** 색을 어둡게 (UiStyle 색에서 만든다) */
    private static Color dim(Color c) {
        return new Color(c.getRed() / 4, c.getGreen() / 4, c.getBlue() / 4);
    }

    /** 로비, 창고, 사무실 문인가 */
    private static boolean isMissionRoom(Room r) {
        return r == Room.LOBBY || r == Room.WAREHOUSE || r == Room.OFFICE;
    }

    private void drawTiles(Graphics2D g) {
        for (int y = 0; y < Constants.MAP_H; y++) {
            for (int x = 0; x < Constants.MAP_W; x++) {
                int k = MapData.tile(x, y);
                int px = OX + x * T, py = OY + y * T;
                if (k == MapData.HALL) {
                    g.setColor(UiStyle.BG);
                    g.fillRect(px, py, T, T);
                    g.setColor(UiStyle.LINE);
                    g.drawRect(px, py, T, T);
                } else if (k == MapData.DOOR) {
                    Room r = MapData.doorAt(x, y);
                    boolean red = r == Room.SERVER || (isMissionRoom(r) && locked);
                    g.setColor(red ? UiStyle.DANGER : UiStyle.ACCENT);
                    g.fillRect(px + 2, py + 4, T - 4, T - 8);
                }
            }
        }
    }

    private void drawBlocks(Graphics2D g) {
        for (MapData.Block b : MapData.BLOCKS) {
            int px = OX + b.x * T + 2, py = OY + b.y * T + 2;
            int w = b.w * T - 4, h = b.h * T - 4;
            boolean server = b.room == Room.SERVER;
            g.setColor(server ? dim(UiStyle.DANGER) : UiStyle.LINE);
            g.fillRoundRect(px, py, w, h, 8, 8);
            if (b.room != null && b.room == inRoom) {
                g.setColor(UiStyle.ACCENT);
                g.setStroke(new BasicStroke(2));
                g.drawRoundRect(px, py, w, h, 8, 8);
                g.setStroke(new BasicStroke(1));
                if (role == Role.EXPERT) {
                    g.setFont(UiStyle.sans(Font.BOLD, 12));
                    g.drawString("해체반 있음", px + w - 76, py + 22);
                }
            }
            g.setColor(UiStyle.TEXT);
            g.setFont(UiStyle.sans(Font.BOLD, 14));
            g.drawString(b.name, px + 10, py + 22);
            g.setFont(UiStyle.sans(Font.PLAIN, 11));
            boolean lockedRoom = isMissionRoom(b.room) && locked;
            g.setColor(server || lockedRoom ? UiStyle.DANGER : UiStyle.SUBTEXT);
            g.drawString(sub(b.room), px + 10, py + 42);
        }
    }

    private String sub(Room r) {
        if (r == null) return "진입 지점";
        switch (r) {
            case LOBBY: return locked ? "LOW · LOCKED" : "LOW · ACCESS";
            case WAREHOUSE: return locked ? "MID · LOCKED" : "MID · ACCESS";
            case OFFICE: return locked ? "HIGH · LOCKED" : "HIGH · ACCESS";
            case SECURITY: return "카드키";
            default: return "해체반 입장 불가";
        }
    }

    /** 경비: 몸 1칸 + 바라보는 쪽 손전등 2칸 */
    private void drawGuard(Graphics2D g) {
        if (gx < 0) return;
        g.setColor(alpha(UiStyle.DANGER, 150));
        for (int i = 1; i <= Constants.GUARD_LIGHT; i++) {
            int lx = gx + gdir * i;
            if (lx < Constants.HALL_LEFT || lx > Constants.HALL_RIGHT) continue;
            g.fillRect(OX + lx * T + 1, OY + gy * T + 1, T - 1, T - 1);
        }
        int px = OX + gx * T, py = OY + gy * T;
        g.setColor(UiStyle.DANGER);
        g.fillRoundRect(px + 3, py + 3, T - 6, T - 6, 6, 6);
        g.setColor(UiStyle.BG);
        // 바라보는 쪽 표시
        int ex = gdir > 0 ? px + T - 9 : px + 6;
        g.fillOval(ex, py + 9, 4, 4);
    }

    private void drawDefuser(Graphics2D g) {
        if (inRoom != null) return;   // 방 안이면 복도에 안 그린다
        int px = OX + dx * T, py = OY + dy * T;
        g.setColor(UiStyle.ACCENT);
        g.fillOval(px + 3, py + 3, T - 6, T - 6);
        g.setColor(UiStyle.BG);
        g.drawOval(px + 3, py + 3, T - 6, T - 6);
        g.setFont(UiStyle.sans(Font.PLAIN, 11));
        g.setColor(UiStyle.ACCENT);
        String label = role == Role.DEFUSER ? "나" : "해체반";
        FontMetrics fm = g.getFontMetrics();
        g.drawString(label, px + (T - fm.stringWidth(label)) / 2, py + T + 12);
    }

    /** 방 화면(동건 12주차)이 붙기 전까지 쓰는 임시 안내 */
    private void drawInRoom(Graphics2D g) {
        g.setColor(alpha(UiStyle.BG, 200));
        g.fillRect(0, 0, UiStyle.MAP_AREA_W, UiStyle.MAP_AREA_H);
        g.setColor(UiStyle.ACCENT);
        g.setFont(UiStyle.sans(Font.BOLD, 24));
        g.drawString(MapData.nameOf(inRoom) + " 안", 40, 190);
        g.setColor(UiStyle.SUBTEXT);
        g.setFont(UiStyle.sans(Font.PLAIN, 16));
        g.drawString("방 화면은 동건 12주차에 붙습니다.", 40, 222);
        g.drawString("Q: 나가기 (임시)", 40, 248);
    }

    /** 들킴 안내 (피그마 05). 해체반은 가운데 큰 상자, 전문가는 아래쪽 띠 */
    private void drawCaught(Graphics2D g) {
        // 들킨 자리를 빨간 테두리로 남겨서 어디서 걸렸는지 보이게 한다
        if (cx >= 0) {
            g.setColor(UiStyle.DANGER);
            g.setStroke(new BasicStroke(3));
            g.drawRect(OX + cx * T + 1, OY + cy * T + 1, T - 2, T - 2);
            g.setStroke(new BasicStroke(1));
        }
        // 안내는 복도를 가리지 않게 아래쪽(보안실·서버실·건물 밖 줄)에 띄운다
        if (role == Role.DEFUSER) {
            int x = OX, y = OY + 12 * T + 4, w = MAP_PX_W, h = 4 * T - 6;
            g.setColor(dim(UiStyle.DANGER).brighter());
            g.fillRoundRect(x, y, w, h, 10, 10);
            g.setColor(UiStyle.DANGER);
            g.setFont(UiStyle.mono(Font.BOLD, 12));
            g.drawString("DETECTED", x + 20, y + 24);
            g.setColor(UiStyle.TEXT);
            g.setFont(UiStyle.sans(Font.BOLD, 26));
            g.drawString("들켰습니다.", x + 20, y + 58);
            g.setFont(UiStyle.sans(Font.PLAIN, 14));
            g.drawString("건물 밖으로 복귀 · 남은 시간은 유지됩니다.", x + 20, y + 82);
        } else {
            int x = OX, y = OY + 13 * T + 2, w = MAP_PX_W, h = 3 * T - 4;
            g.setColor(dim(UiStyle.DANGER).brighter());
            g.fillRoundRect(x, y, w, h, 8, 8);
            g.setColor(UiStyle.TEXT);
            g.setFont(UiStyle.sans(Font.PLAIN, 15));
            g.drawString("해체반 발각 · 진행 초기화", x + 16, y + h / 2 + 6);
        }
    }

    private void drawSide(Graphics2D g) {
        int x = SIDE_X, w = UiStyle.SIDE_W, h = UiStyle.SIDE_H;
        g.setColor(UiStyle.PANEL);
        g.fillRect(x, 0, w, h);
        int tx = x + 16;

        if (role == Role.DEFUSER) {
            String title, l1, l2;
            if (caughtShow) {
                title = "다시 침투하세요"; l1 = "카드키와 미션이"; l2 = "초기화되었습니다.";
            } else if (inRoom == Room.SECURITY) {
                title = "출입 권한 확보"; l1 = "카드키를 얻었습니다."; l2 = "이제 세 방에 들어갈 수 있습니다.";
            } else if (inRoom != null) {
                title = MapData.nameOf(inRoom) + " 미션"; l1 = "전문가의 매뉴얼을 듣고"; l2 = "문제를 푸세요.";
            } else if (locked) {
                title = "먼저 보안실로"; l1 = "카드키가 있어야"; l2 = "세 미션 방에 들어갈 수 있습니다.";
            } else {
                title = "다음 방으로 이동"; l1 = "전문가의 안내에 따라"; l2 = "경비를 피해 이동하세요.";
            }
            g.setFont(UiStyle.mono(Font.BOLD, 12));
            g.setColor(UiStyle.ACCENT);
            g.drawString("OBJECTIVE", tx, 28);
            g.setFont(UiStyle.sans(Font.BOLD, 18));
            g.setColor(caughtShow ? UiStyle.DANGER : UiStyle.TEXT);
            g.drawString(title, tx, 64);
            g.setFont(UiStyle.sans(Font.PLAIN, 13));
            g.setColor(UiStyle.SUBTEXT);
            g.drawString(l1, tx, 94);
            g.drawString(l2, tx, 114);

            g.setFont(UiStyle.mono(Font.BOLD, 12));
            g.setColor(UiStyle.ACCENT);
            g.drawString("CONTROLS", tx, 250);
            g.setFont(UiStyle.sans(Font.PLAIN, 13));
            g.setColor(UiStyle.TEXT);
            g.drawString("↑ ↓ ← →  이동", tx, 278);
            g.drawString("E  문 위에서 입장", tx, 298);
            g.drawString("Enter  채팅", tx, 318);
            g.setColor(UiStyle.SUBTEXT);
            g.drawString("채팅을 보내면 다시 맵으로", tx, 338);
            g.drawString("시야 / 주변 " + Constants.VISION_RADIUS + "칸", tx, 400);
        } else {
            g.setFont(UiStyle.mono(Font.BOLD, 12));
            g.setColor(UiStyle.INFO);
            g.drawString("SURVEILLANCE", tx, 28);
            g.setFont(UiStyle.sans(Font.BOLD, 18));
            g.setColor(UiStyle.TEXT);
            g.drawString("해체반 위치", tx, 64);
            g.setFont(UiStyle.mono(Font.PLAIN, 14));
            g.setColor(UiStyle.ACCENT);
            g.drawString(inRoom == null ? "(" + dx + ", " + dy + ")" : MapData.nameOf(inRoom) + " 안", tx, 90);
            g.setFont(UiStyle.sans(Font.BOLD, 18));
            g.setColor(UiStyle.TEXT);
            g.drawString("경비 위치", tx, 130);
            g.setFont(UiStyle.mono(Font.PLAIN, 14));
            g.setColor(UiStyle.DANGER);
            g.drawString(gx < 0 ? "-" : "(" + gx + ", " + gy + ") " + (gdir > 0 ? "→" : "←"), tx, 156);
            g.setFont(UiStyle.sans(Font.PLAIN, 13));
            g.setColor(locked ? UiStyle.DANGER : UiStyle.ACCENT);
            g.drawString(locked ? "방 잠김 · 카드키 없음" : "방 열림 · 카드키 있음", tx, 196);
            g.setColor(UiStyle.SUBTEXT);
            g.drawString("CCTV 목록은 13주차", tx, 236);
            g.drawString("Enter  채팅", tx, 262);
            g.drawString("차단 " + Constants.CCTV_OFF_SEC + "초 / 재사용 " + Constants.CCTV_COOLDOWN_SEC + "초", tx, 400);
        }
    }

    // ================= 혼자 테스트 =================

    /** 서버 없이 맵만 띄워 본다. 인자에 EXPERT 를 주면 전문가 화면. */
    public static void main(String[] args) {
        Role r = (args.length > 0 && "EXPERT".equals(args[0])) ? Role.EXPERT : Role.DEFUSER;
        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("HallPanel 테스트 - " + r);
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            HallPanel p = new HallPanel(r);
            p.setGuard(5, 7, 1);
            f.setContentPane(p);
            f.pack();
            f.setResizable(false);
            f.setLocationRelativeTo(null);
            f.setVisible(true);
            p.requestFocusInWindow();
        });
    }
}
