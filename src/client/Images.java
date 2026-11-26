package client;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * 담당: 하늘
 * 하는 일: res/images 의 이미지를 한 번만 읽어 두고 꺼내 쓰게 한다. 파일 이름은 res/images/README.md 표를 따른다.
 * 주차: 13주차
 * 이미지 파일이 없어도 게임이 돌아가야 한다. 없으면 null을 돌려주고, 그리는 쪽에서 색 사각형으로 대신한다.
 */
public final class Images {
    private Images() {}

    private static final String DIR = "res/images/";
    /** 한 번 읽은 이미지 (없던 파일도 null 로 기억해서 매번 디스크를 보지 않는다). EDT 에서만 쓴다. */
    private static final Map<String, BufferedImage> CACHE = new HashMap<>();

    /** 파일 이름으로 이미지를 꺼낸다. 없거나 못 읽으면 null. */
    public static BufferedImage get(String fileName) {
        if (CACHE.containsKey(fileName)) return CACHE.get(fileName);
        BufferedImage img = null;
        File f = new File(DIR + fileName);
        if (f.exists()) {
            try {
                img = ImageIO.read(f);
            } catch (Exception e) {
                System.out.println("[Images] 읽지 못함: " + f.getPath() + " (" + e.getMessage() + ")");
            }
        }
        CACHE.put(fileName, img);
        return img;
    }

    /** 있으면 (x, y)에 size x size 로 그리고 true, 없으면 아무것도 안 하고 false. */
    public static boolean draw(Graphics2D g, String fileName, int x, int y, int size) {
        BufferedImage img = get(fileName);
        if (img == null) return false;
        g.drawImage(img, x, y, size, size, null);
        return true;
    }
}
