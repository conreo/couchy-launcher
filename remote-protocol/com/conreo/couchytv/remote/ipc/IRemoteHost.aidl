package com.conreo.couchytv.remote.ipc;

import android.view.KeyEvent;
import com.conreo.couchytv.remote.ipc.IRemoteCompanion;

interface IRemoteHost {
    oneway void connect(IRemoteCompanion companion);
    boolean filterKey(in KeyEvent event);
    oneway void interruptKeys();
    oneway void globalActionFailed(int action);
}
