package deustomurder.gdx;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;

/**
 * A 21x18 tile board: nine rooms in a 3x3 grid separated by corridors.
 * Nodes 0..W*H-1 are tiles; node W*H+r is room r as a whole. Entering a room ends a move.
 */
final class Board {
    static final int W = 21, H = 18, NODES = W * H + 9;

    private static final int[] COL_X = {1, 8, 15}, COL_W = {5, 5, 5};
    private static final int[] ROW_Y = {1, 7, 13}, ROW_H = {4, 4, 4};

    /** Starting tile of each suspect, in Cards.SUSPECTS order. */
    static final int[] START_TILES = {t(0, 3), t(0, 14), t(20, 3), t(20, 14), t(10, 0), t(10, 17)};

    enum Side { RIGHT, LEFT, BOTTOM, TOP }

    /** A door: the corridor tile outside it and the room tile it belongs to. */
    record Door(int outside, int insideX, int insideY, Side side) {
    }

    static final class Room {
        final int index, x, y, w, h;
        final List<Door> doors = new ArrayList<>();

        Room(int index, int x, int y, int w, int h) {
            this.index = index;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }
    }

    final Room[] rooms = new Room[9];
    private final int[] roomOfTile = new int[W * H];
    private final int[][] neighbours = new int[NODES][];

    Board() {
        Arrays.fill(roomOfTile, -1);
        for (int gy = 0; gy < 3; gy++) {
            for (int gx = 0; gx < 3; gx++) {
                Room room = new Room(gy * 3 + gx, COL_X[gx], ROW_Y[gy], COL_W[gx], ROW_H[gy]);
                rooms[room.index] = room;
                for (int y = room.y; y < room.y + room.h; y++) {
                    for (int x = room.x; x < room.x + room.w; x++) {
                        roomOfTile[t(x, y)] = room.index;
                    }
                }
                int midX = room.x + room.w / 2, midY = room.y + room.h / 2;
                // Doors face the inside of the board, so corner rooms get two and the centre room four.
                if (gx < 2) room.doors.add(new Door(t(room.x + room.w, midY), room.x + room.w - 1, midY, Side.RIGHT));
                if (gx > 0) room.doors.add(new Door(t(room.x - 1, midY), room.x, midY, Side.LEFT));
                if (gy < 2) room.doors.add(new Door(t(midX, room.y + room.h), midX, room.y + room.h - 1, Side.BOTTOM));
                if (gy > 0) room.doors.add(new Door(t(midX, room.y - 1), midX, room.y, Side.TOP));
            }
        }
        buildGraph();
    }

    private void buildGraph() {
        List<List<Integer>> adj = new ArrayList<>(NODES);
        for (int i = 0; i < NODES; i++) adj.add(new ArrayList<>());
        int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                if (!isCorridor(x, y)) continue;
                for (int[] s : steps) {
                    int nx = x + s[0], ny = y + s[1];
                    if (nx >= 0 && ny >= 0 && nx < W && ny < H && isCorridor(nx, ny)) adj.get(t(x, y)).add(t(nx, ny));
                }
            }
        }
        for (Room room : rooms) {
            for (Door door : room.doors) {
                adj.get(door.outside()).add(roomNode(room.index));
                adj.get(roomNode(room.index)).add(door.outside());
            }
        }
        for (int i = 0; i < NODES; i++) neighbours[i] = adj.get(i).stream().mapToInt(Integer::intValue).toArray();
    }

    static int t(int x, int y) {
        return y * W + x;
    }

    static int roomNode(int room) {
        return W * H + room;
    }

    static boolean isRoomNode(int node) {
        return node >= W * H;
    }

    static int roomOf(int node) {
        return node - W * H;
    }

    boolean isCorridor(int x, int y) {
        return roomOfTile[t(x, y)] < 0;
    }

    /** The node under a tile, or -1 outside the board. */
    int nodeAt(int x, int y) {
        if (x < 0 || y < 0 || x >= W || y >= H) return -1;
        int room = roomOfTile[t(x, y)];
        return room >= 0 ? roomNode(room) : t(x, y);
    }

    /** Breadth-first search up to maxSteps. It never passes through a room other than the start. */
    Search search(int start, int maxSteps) {
        int[] dist = new int[NODES], parent = new int[NODES];
        Arrays.fill(dist, -1);
        Arrays.fill(parent, -1);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        dist[start] = 0;
        queue.add(start);
        while (!queue.isEmpty()) {
            int n = queue.poll();
            if (dist[n] == maxSteps || (n != start && isRoomNode(n))) continue;
            for (int m : neighbours[n]) {
                if (dist[m] < 0) {
                    dist[m] = dist[n] + 1;
                    parent[m] = n;
                    queue.add(m);
                }
            }
        }
        return new Search(start, dist, parent);
    }

    record Search(int start, int[] dist, int[] parent) {
        /** True for every node the move can end on; the start itself is excluded. */
        boolean reaches(int node) {
            return node >= 0 && dist[node] > 0;
        }

        /** Nodes from the start to the goal, both included. */
        List<Integer> pathTo(int goal) {
            LinkedList<Integer> path = new LinkedList<>();
            for (int n = goal; n != -1; n = parent[n]) path.addFirst(n);
            return path;
        }
    }
}
