package client;

import common.Role;
import javax.swing.JPanel;

/**
 * 담당: 하늘
 * 하는 일: 복도 맵(가운데 840x430 영역: 맵 568x430 + 오른쪽 칸 248x430), 키 입력, 해체반 시야(마름모, 5칸).
 *          EXPERT로 만들면 시야 제한 없이 전체 맵(경비, CCTV 위치 포함)을 보여 준다.
 * 주차: 11주차
 * 타일은 UiStyle.TILE(24px). 처음에는 서버 없이 혼자 띄워서 색 사각형으로 확인한다.
 * 동건의 GameClient(해체반 복도 카드)와 ExpertPanel(관제 탭)이 new HallPanel(역할)로 만든다. 생성자 모양은 바꾸지 않는다.
 */
public class HallPanel extends JPanel {
    private final Role role;

    public HallPanel(Role role) {
        this.role = role;
        // TODO 11주차
    }
}
