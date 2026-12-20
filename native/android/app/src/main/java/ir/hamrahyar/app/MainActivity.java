package ir.hamrahyar.app;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(AdhanBackgroundPlugin.class);
        registerPlugin(MafatihDownloadPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
