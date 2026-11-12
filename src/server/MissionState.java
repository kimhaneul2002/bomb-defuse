package server;

import common.Room;
import common.WireColor;

/**
 * 담당: 동건
 * 하는 일: 방별 문제와 정답, 모은 전선, 실수 횟수를 담는다. 전선과 실수는 여기서만 센다.
 * 주차: 3~4주차
 * 하늘 쪽 코드(OfficeLogic, FieldLogic)도 아래 세 메서드를 부른다. 이름과 모양을 바꾸면 하늘에게 알린다.
 */
public class MissionState {
    /** 방 하나를 클리어해서 전선을 얻었을 때. */
    public synchronized void addWire(Room room, WireColor color) {
        // TODO 3주차
    }

    /** 틀렸을 때 실수 +1. */
    public synchronized void addMistake() {
        // TODO 3주차
    }

    /** 들켰을 때: 미션, 전선, 정답을 모두 새로 정한다. (실수 횟수와 남은 시간은 유지) */
    public synchronized void reset() {
        // TODO 4주차
    }
}
