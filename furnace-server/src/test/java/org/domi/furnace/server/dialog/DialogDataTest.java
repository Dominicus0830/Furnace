package org.domi.furnace.server.dialog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.domi.furnace.server.command.arguments.TagParser;
import org.domi.furnace.server.item.Snbt;
import org.junit.jupiter.api.Test;

// 기대값은 바닐라 1.21.8 Dialog.DIRECT_CODEC 로 읽어 다시 적은 결과다.
class DialogDataTest {

    private static String decode(String snbt) throws Exception {
        return Snbt.write(DialogData.decode(TagParser.parseTag(snbt)));
    }

    private static void same(String expected, String input) throws Exception {
        assertEquals(Snbt.write(TagParser.parseTag(expected)), decode(input));
    }

    @Test
    void writesVanillaForm() throws Exception {
        same("{type:'minecraft:notice',title:'hi'}",
                "{type:'notice',title:{text:'hi'},pause:1b,after_action:'close',action:{label:{translate:'gui.ok'},width:150}}");
        same("{type:'minecraft:notice',title:'x',body:{type:'minecraft:item',item:{id:'minecraft:stone',count:1}}}",
                "{type:'notice',title:'x',body:[{type:'item',item:{id:'stone',count:0},width:16}]}");
        same("{type:'minecraft:dialog_list',title:'x',dialogs:'minecraft:server_links',columns:1}",
                "{type:'dialog_list',title:'x',dialogs:['server_links'],columns:1,button_width:150}");
    }

    @Test
    void rejectsWhatVanillaRejects() {
        for (String bad : new String[] {
                "{title:'x'}",
                "{type:'notice'}",
                "{type:'notice',title:'x',after_action:'none'}",
                "{type:'multi_action',title:'x',actions:[]}",
                "{type:'dialog_list',title:'x',dialogs:['server_links',{type:'notice',title:'y'}]}",
                "{type:'notice',title:'x',body:{type:'item',item:{id:'stone',count:99}}}",
                "{type:'notice',title:'x',action:{label:'a',action:{type:'open_file',path:'/'}}}",
                "{type:'notice',title:'x',action:{label:'a',action:{type:'dynamic/run_command',template:'say hi'}}}",
        }) {
            assertThrows(DialogData.Invalid.class, () -> decode(bad), bad);
        }
    }
}
