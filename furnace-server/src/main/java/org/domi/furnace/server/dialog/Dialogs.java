// 대화 창 하나를 보내는 패킷 만들기 — id(등록된 것) 또는 직접 정의.
package org.domi.furnace.server.dialog;

import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.ShowDialog;
import org.domi.furnace.server.net.registry.RegistrySet;

public final class Dialogs {

    private Dialogs() {}

    /** 등록된 id 의 패킷. 없으면 null. */
    public static ShowDialog byId(String id) {
        ResourceId r = ResourceId.tryParse(id);
        int index = r == null ? -1 : RegistrySet.current().indexOf(DialogData.REGISTRY, r.toString());
        return index < 0 ? null : new ShowDialog(index, null);
    }

    /** 직접 정의의 패킷(틀리면 DialogData.Invalid). */
    public static ShowDialog inline(Object definition) { return new ShowDialog(-1, DialogData.decode(definition)); }

    public static ShowDialog inlineDecoded(NbtCompound canonical) { return new ShowDialog(-1, canonical); }
}
