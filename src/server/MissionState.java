package server;

import common.Room;
import common.WireColor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 담당: 동건
 * 하는 일: 방별 문제와 정답, 모은 전선, 실수 횟수를 담는다. 전선과 실수는 여기서만 센다.
 * 주차: 12주차(로비, 전선, 실수), 13주차(창고 모스, 사무실 회로)
 * 하늘 쪽 FieldLogic이 들켰을 때 reset()을 부른다. 이름과 모양을 바꾸면 하늘에게 알린다.
 *
 * UserService 스레드와 TickThread가 같이 만지므로 값을 읽고 바꾸는 메서드는 모두 synchronized.
 * 문제는 MissionLogic이 만들어 여기에 넣는다. 정답은 서버 안에만 두고 클라이언트에 보내지 않는다.
 */
public class MissionState {
    /** 방마다 클리어하면 받는 전선 색 (판마다 무작위, 서로 다름) */
    private final Map<Room, WireColor> roomWire = new EnumMap<>(Room.class);
    /** 클리어한 방과 얻은 전선 색 */
    private final Map<Room, WireColor> collected = new EnumMap<>(Room.class);
    /** 실수 횟수 (들켜도 유지, 새 게임에서만 0) */
    private int mistakes = 0;
    /** 폭탄에서 자른 전선 */
    private final EnumSet<WireColor> cut = EnumSet.noneOf(WireColor.class);

    // ---- 로비 금고 (처음 들어갈 때 MissionLogic이 만든다. 없으면 null) ----
    private String[] lobbySymbols;              // 해체반 화면에 보이는 기호 4개
    private Map<String, Integer> lobbyTable;    // 전문가 매뉴얼: 기호 6개 -> 숫자
    private String lobbyAnswer;                 // 정답 숫자 4자리

    // ---- 창고 모스 (처음 들어갈 때 MissionLogic이 만든다. 없으면 null) ----
    private String[] warehouseSignals;          // 해체반 램프로 깜빡일 신호 3개 (".-" 같은 글자별 신호)
    private Map<String, String> warehouseTable; // 전문가 부호표: 글자 8개 -> 신호
    private String warehouseAnswer;             // 정답 단어 (세 글자)

    // ---- 사무실 회로 (처음 들어갈 때 OfficeLogic이 만든다. 없으면 null) ----
    // 램프 9개는 비트로 센다: 1번 램프 = 1<<0, ..., 9번 램프 = 1<<8. 켜진 비트가 켜진 램프.
    private int[] officeMasks;                  // 스위치 A~E가 뒤집는 램프 3개씩
    private int officeStart;                    // 처음 켜져 있는 램프
    private int officeLamps;                    // 지금 켜져 있는 램프
    private int officePresses;                  // 이번 시도에서 누른 횟수
    private int officeLeft;                     // 이번 시도의 남은 초

    public MissionState() {
        newGame();
    }

    /** 새 게임: 문제를 비우고 방별 전선 색을 새로 정한다. (GameState.reset 에서 부른다) */
    public synchronized void newGame() {
        clearProblems();
        mistakes = 0;
    }

    private void clearProblems() {
        List<WireColor> colors = new ArrayList<>(List.of(WireColor.values()));
        Collections.shuffle(colors);
        roomWire.clear();
        collected.clear();
        cut.clear();
        roomWire.put(Room.LOBBY, colors.get(0));
        roomWire.put(Room.WAREHOUSE, colors.get(1));
        roomWire.put(Room.OFFICE, colors.get(2));
        lobbySymbols = null;
        lobbyTable = null;
        lobbyAnswer = null;
        warehouseSignals = null;
        warehouseTable = null;
        warehouseAnswer = null;
        officeMasks = null;
    }

    /** 그 방을 클리어하면 받는 전선 색 */
    public synchronized WireColor getWire(Room room) {
        return roomWire.get(room);
    }

    // ================= 로비 금고 =================

    public synchronized boolean hasLobby() {
        return lobbyAnswer != null;
    }

    /** MissionLogic이 만든 로비 문제를 넣는다. */
    public synchronized void setLobby(String[] symbols, Map<String, Integer> table, String answer) {
        lobbySymbols = symbols.clone();
        lobbyTable = new LinkedHashMap<>(table);
        lobbyAnswer = answer;
    }

    /** 해체반에게 보여 줄 기호 4개 (복사본) */
    public synchronized String[] getLobbySymbols() {
        return lobbySymbols == null ? null : lobbySymbols.clone();
    }

    /** 전문가 매뉴얼 변환표 (복사본) */
    public synchronized Map<String, Integer> getLobbyTable() {
        return lobbyTable == null ? null : new LinkedHashMap<>(lobbyTable);
    }

    /** 제출한 답이 로비 정답과 같은지 (12주차 ②에서 /submit 판정에 쓴다) */
    public synchronized boolean isLobbyAnswer(String answer) {
        return lobbyAnswer != null && lobbyAnswer.equals(answer);
    }

    // ================= 창고 모스 =================

    public synchronized boolean hasWarehouse() {
        return warehouseAnswer != null;
    }

    /** MissionLogic이 만든 창고 문제를 넣는다. */
    public synchronized void setWarehouse(String[] signals, Map<String, String> table, String answer) {
        warehouseSignals = signals.clone();
        warehouseTable = new LinkedHashMap<>(table);
        warehouseAnswer = answer;
    }

    /** 해체반 램프로 보여 줄 신호 3개 (복사본) */
    public synchronized String[] getWarehouseSignals() {
        return warehouseSignals == null ? null : warehouseSignals.clone();
    }

    /** 전문가 부호표 (복사본) */
    public synchronized Map<String, String> getWarehouseTable() {
        return warehouseTable == null ? null : new LinkedHashMap<>(warehouseTable);
    }

    public synchronized boolean isWarehouseAnswer(String answer) {
        return warehouseAnswer != null && warehouseAnswer.equals(answer);
    }

    // ================= 사무실 회로 =================

    public synchronized boolean hasOffice() {
        return officeMasks != null;
    }

    /** OfficeLogic이 만든 회로 문제를 넣고 첫 시도를 시작한다. */
    public synchronized void setOffice(int[] masks, int start) {
        officeMasks = masks.clone();
        officeStart = start;
        restartOffice();
    }

    /** 스위치 A~E가 뒤집는 램프 (복사본) */
    public synchronized int[] getOfficeMasks() {
        return officeMasks == null ? null : officeMasks.clone();
    }

    /** 다시 시도: 램프를 처음 상태로, 누른 횟수 0, 시간은 처음부터 */
    public synchronized void restartOffice() {
        officeLamps = officeStart;
        officePresses = 0;
        officeLeft = common.Constants.OFFICE_TIME_SEC;
    }

    /** 스위치 하나를 누른다 (램프 3개 반전, 누른 횟수 +1). */
    public synchronized void pressOffice(int sw) {
        officeLamps ^= officeMasks[sw];
        officePresses++;
    }

    /** 1초 지남. 남은 초를 돌려준다. */
    public synchronized int tickOffice() {
        if (officeLeft > 0) officeLeft--;
        return officeLeft;
    }

    /** {켜진 램프, 누른 횟수, 남은 초} 를 한 번에 읽는다 (중간에 바뀌지 않게) */
    public synchronized int[] getOfficeNow() {
        return new int[]{officeLamps, officePresses, officeLeft};
    }

    // ================= 전선, 실수 =================

    /** 방 하나를 클리어해서 전선을 얻었을 때. 이미 클리어한 방이면 false. */
    public synchronized boolean addWire(Room room, WireColor color) {
        if (collected.containsKey(room)) return false;
        collected.put(room, color);
        return true;
    }

    public synchronized boolean isCleared(Room room) {
        return collected.containsKey(room);
    }

    /** 지금까지 모은 전선 색 (복사본) */
    public synchronized Map<Room, WireColor> getCollected() {
        return new EnumMap<>(collected);
    }

    // ================= 폭탄 =================

    public enum CutResult { OK, BAD, ALREADY }

    /** 전선 하나를 자른다. 모은 색이면 OK, 아니면 BAD, 이미 잘랐으면 ALREADY. */
    public synchronized CutResult cut(WireColor c) {
        if (!cut.add(c)) return CutResult.ALREADY;
        return collected.containsValue(c) ? CutResult.OK : CutResult.BAD;
    }

    /** 모은 색을 모두 잘랐는지 (모은 전선이 다 있을 때만 true) */
    public synchronized boolean allCut() {
        return collected.size() >= common.Constants.WIRES_TO_COLLECT && cut.containsAll(collected.values());
    }

    /** 틀렸을 때 실수 +1. 늘어난 실수 횟수를 돌려준다. */
    public synchronized int addMistake() {
        return ++mistakes;
    }

    public synchronized int getMistakes() {
        return mistakes;
    }

    /** 들켰을 때: 미션, 전선, 정답을 모두 새로 정한다. (실수 횟수와 남은 시간은 유지) */
    public synchronized void reset() {
        clearProblems();   // 방별 전선 색 새로, 모은 전선·자른 전선·문제 비우기 (다음 입장 때 새 문제)
    }
}
