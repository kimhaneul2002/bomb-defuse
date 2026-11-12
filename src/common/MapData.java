package common;

/**
 * 담당: 하늘
 * 하는 일: 지도 칸 정보(건물 밖, 복도, 벽, 문 위치). 서버와 클라이언트가 둘 다 읽기만 한다.
 * 주차: 11주차
 * 크기는 Constants(MAP_W 22 x MAP_H 16, 복도 y 4~11)를 따른다.
 */
public final class MapData {
    private MapData() {}

    // TODO: 칸 종류(벽, 복도, 문, 건물 밖)를 담은 배열
    // TODO: static boolean isWalkable(int x, int y)
    // TODO: static Room doorAt(int x, int y)   (문이 아니면 null)
}
