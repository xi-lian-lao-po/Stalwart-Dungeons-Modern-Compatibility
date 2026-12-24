package com.hp.stalwartcompat.mixin;

import com.hp.stalwartcompat.StalwartDungeonsModernCompat;
import java.util.List;
import net.neoforged.fml.ModLoadingIssue;
import net.neoforged.neoforge.client.loading.ClientModLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = ClientModLoader.class, remap = false)
abstract class ClientWarningsMixin {
    // 仅调整主菜单前的展示副本，不修改加载器的诊断记录及错误处理。
    @ModifyVariable(method = "completeModLoading", at = @At("STORE"), ordinal = 0, require = 0)
    private static List<ModLoadingIssue> stalwart$verifiedArchive(List<ModLoadingIssue> issues) {
        return issues.stream().filter(issue -> issue.severity() != ModLoadingIssue.Severity.WARNING
                || !"fml.modloadingissue.brokenfile.minecraft_forge".equals(issue.translationKey())
                || !StalwartDungeonsModernCompat.isOriginal(issue.affectedPath())).toList();
    }
}
