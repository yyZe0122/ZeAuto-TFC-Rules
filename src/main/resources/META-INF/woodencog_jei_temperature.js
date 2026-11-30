var Opcodes = Java.type('org.objectweb.asm.Opcodes');

function initializeCoreMod() {
    return {
        'woodencog_basin_item_heat_style': {
            'target': {
                'type': 'METHOD',
                'class': 'net.chauvedev.woodencog.mixin.jei.MixinBasinCategory',
                'methodName': 'draw',
                'methodDesc': '(Lcom/simibubi/create/content/processing/basin/BasinRecipe;' +
                    'Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;Lnet/minecraft/client/gui/GuiGraphics;DD' +
                    'Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V'
            },
            'transformer': useItemHeatStyle
        }
    };
}

// ModLauncher supplies these bytes to Mixin before it resolves the types in the JEI handler.
function useItemHeatStyle(method) {
    var oldStyle = 'net/dries007/tfc/config/TemperatureDisplayStyle';
    var itemStyle = 'net/dries007/tfc/config/ItemTemperatureDisplayStyle';
    var cast = null;
    var format = null;
    for (var insn = method.instructions.getFirst(); insn !== null; insn = insn.getNext()) {
        if (insn.getOpcode() === Opcodes.CHECKCAST && (insn.desc == oldStyle || insn.desc == itemStyle)) {
            cast = insn;
        }
        if (insn.getOpcode() === Opcodes.INVOKEVIRTUAL && (insn.owner == oldStyle || insn.owner == itemStyle)
                && insn.name == 'formatColored' && insn.desc == '(F)Lnet/minecraft/network/chat/MutableComponent;') {
            format = insn;
        }
    }
    if (cast === null || format === null) throw new Error('WoodenCog basin temperature display instructions not found');
    cast.desc = itemStyle;
    format.owner = itemStyle;
    return method;
}
