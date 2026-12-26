package io.github.halfmasa.xaerobinding.mixin;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.feature.voxy.VoxyImportReport;
import me.cortex.voxy.client.ClientImportManager;
import me.cortex.voxy.commonImpl.importers.IDataImporter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.ClientImportManager$ClientImportTask", remap = false)
public abstract class VoxyImportTaskMixin
{
    @Unique private VoxyImportReport halfmasa$importReport;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void halfmasa$beginImport(ClientImportManager manager, IDataImporter importer, CallbackInfo ci)
    {
        this.halfmasa$importReport = new VoxyImportReport(importer.getEngine());
    }

    @Inject(method = "onCompleted", at = @At("RETURN"))
    private void halfmasa$reportImport(int total, CallbackInfo ci)
    {
        this.halfmasa$importReport.finish();
    }
}
//#endif
