// 엑스레이 막기의 청크 하나 몫: 이웃 청크에 줄 면과, 캐시된 본문이 어떤 이웃을 보고 만들어졌는지.
package org.domi.furnace.server.world;

import java.util.concurrent.CompletableFuture;

/** 주인 region 스레드 전용(plainInflight 만 직렬화 풀이 읽는다). */
final class AntiXrayColumn {

    /** 이 청크의 네 면(AntiXray.WEST…)과 그것을 뜬 때의 내용 판·모양 세대·설정. */
    private final long[][] faces = new long[4][];
    private final long[] faceMod = new long[4];
    private final int[] faceLooks = new int[4];
    private final AntiXray[] faceFor = new AntiXray[4];

    /** ChunkColumn 의 본문 캐시를 만든 설정(null = 끈 채 만듦)과 그때의 이웃 면. */
    AntiXray bodyFor;
    long[][] bodyFaces;

    /** 이웃이 아직 없어 막힌 것으로 보고 만든 본문이 있는 쪽(비트 = 면 번호). 그 이웃이 올라오면 드러난 칸을 다시 보낸다. */
    int assumed;

    /** 우회 권한이 있는 플레이어에게 줄, 가리지 않은 본문. */
    private byte[] plainBody;
    private int plainLooks;
    private boolean plainUsed;
    volatile CompletableFuture<byte[]> plainInflight;

    /** 지금 내용의 면. 다시 재도 같으면 앞의 배열을 그대로 준다(본문 비교가 참조 비교로 끝나게). */
    long[] face(AntiXray x, ChunkColumn col, int side) {
        int looks = org.domi.furnace.server.block.CustomBlockHooks.epoch();
        long[] f = faces[side];
        if (f != null && faceFor[side] == x && faceMod[side] == col.modCount() && faceLooks[side] == looks) return f;
        long[] now = x.face(col, side);
        if (f == null || !java.util.Arrays.equals(f, now)) faces[side] = f = now;
        faceFor[side] = x;
        faceMod[side] = col.modCount();
        faceLooks[side] = looks;
        return f;
    }

    byte[] plainBody() {
        plainUsed = true;
        return plainBody != null && plainLooks == org.domi.furnace.server.block.CustomBlockHooks.epoch() ? plainBody : null;
    }

    /** {@link ChunkColumn#ageBody}. */
    void agePlain() {
        if (!plainUsed) plainBody = null;
        plainUsed = false;
    }

    void plainBody(byte[] body, int looks) {
        plainBody = body;
        plainLooks = looks;
        plainUsed = true;
    }

    void dropPlainBody() { plainBody = null; }

    /** 청크 내용·빛이 바뀌었다(ChunkColumn.touch·lightTouched). */
    void dropPlain() {
        plainBody = null;
        if (plainInflight != null) plainInflight = null;
    }
}
