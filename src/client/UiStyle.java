package client;

import java.awt.Color;
import java.awt.Font;
import java.io.File;

/**
 * 담당: 하늘 (값 관리). 화면 만들 때는 둘 다 읽어서 쓴다.
 * 화면 크기, 색, 글꼴을 한곳에 모아 둔 상수. 값의 출처는 docs/UI_LAYOUT.md (피그마 심플버전).
 * 화면을 만들 때 숫자나 색을 직접 쓰지 말고 여기 값을 쓴다. 바꿀 때는 UI_LAYOUT.md도 같이 고친다.
 */
public final class UiStyle {
    private UiStyle() {}

    // ---- 크기 (px) ----
    public static final int WINDOW_W = 824, WINDOW_H = 786;   // 게임 창 전체 (14주차: 가로 888 -> 824, 채팅 늘림)
    public static final int TITLE_H = 74;                      // 제목줄 높이 (폭은 창 전체)
    public static final int MAP_AREA_W = 568, MAP_AREA_H = 430; // 맵 영역 (복도 맵, 방 화면)
    public static final int SIDE_W = 208, SIDE_H = 430;        // 오른쪽 정보 칸 (14주차: 248 -> 208)
    public static final int STATUS_W = 792, STATUS_H = 66;     // 상태 줄
    public static final int CHAT_W = 792, CHAT_H = 140;        // 채팅 (TEAM COMMS) (14주차: 높이 94 -> 140, 5~6줄)
    public static final int PAD = 16;                          // 바깥 여백 (14주차: 24 -> 16)
    public static final int GAP = 16;                          // 영역 사이 간격 (14주차: 24 -> 16)
    /** 가운데 영역 전체 폭 (맵 영역 + 간격 + 오른쪽 칸) = 792 */
    public static final int CENTER_W = MAP_AREA_W + GAP + SIDE_W;

    // ---- 맵 타일 ----
    // 복도 격자는 Constants.MAP_W(22) x 8줄. 타일 24px이면 528px. 이미지 원본은 72px(24의 3배).
    public static final int TILE = 24;

    // ---- 색 ----
    public static final Color BG     = new Color(0x081420);    // 창 배경
    public static final Color PANEL  = new Color(0x17283A);    // 패널, 입력칸
    public static final Color LINE   = new Color(0x31465A);    // 테두리, 비활성, 격자
    public static final Color ACCENT = new Color(0xD5FF5F);    // 주요 버튼, 선택 탭, 타이머
    public static final Color INFO   = new Color(0x79CFFF);    // 전문가 쪽 강조, 보조 버튼
    public static final Color DANGER = new Color(0xFF7474);    // 들킴, 실수, 잠김, 실패
    public static final Color TEXT   = new Color(0xE6EDF3);    // 기본 글자
    public static final Color SUBTEXT = new Color(0x8A9BB0);   // 보조 글자

    // ---- 글꼴 ----
    // res/fonts/ 에 파일이 있으면 그 글꼴을, 없으면 Java 기본 글꼴을 쓴다.
    private static final Font SANS = load("res/fonts/NotoSansKR-Regular.ttf", "Dialog");
    private static final Font MONO = load("res/fonts/IBMPlexMono-Regular.ttf", "Monospaced");

    /** 본문·제목용. 크기는 16, 18, 24, 32 중에서 쓴다. */
    public static Font sans(int style, float size) { return SANS.deriveFont(style, size); }

    /** 타이머, 좌표, 작은 라벨용. */
    public static Font mono(int style, float size) { return MONO.deriveFont(style, size); }

    private static Font load(String path, String fallback) {
        try {
            File f = new File(path);
            if (f.exists()) return Font.createFont(Font.TRUETYPE_FONT, f);
        } catch (Exception e) {
            System.out.println("[UiStyle] 글꼴을 불러오지 못함: " + path + " → " + fallback + " 사용");
        }
        return new Font(fallback, Font.PLAIN, 16);
    }
}
