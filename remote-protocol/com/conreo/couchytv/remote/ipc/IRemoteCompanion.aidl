package com.conreo.couchytv.remote.ipc;

oneway interface IRemoteCompanion {
    void requestKeyFilter(boolean enabled);
    void openCouchy();
    void runGlobalAction(int action);
}
