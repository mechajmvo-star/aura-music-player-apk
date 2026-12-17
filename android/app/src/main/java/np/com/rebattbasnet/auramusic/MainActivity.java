package np.com.rebattbasnet.auramusic;

import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(android.os.Bundle savedInstanceState) {
        registerPlugin(DeviceMusicPlugin.class);
        registerPlugin(AuraPlaybackPlugin.class);
        super.onCreate(savedInstanceState);
    }
}package np.com.rebattbasnet.auramusic;
import com.getcapacitor.BridgeActivity;
public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(android.os.Bundle savedInstanceState) {
        registerPlugin(DeviceMusicPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
