package com.nexo.editor;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(NexoNativePlugin.class);
        super.onCreate(savedInstanceState);
    }
}
