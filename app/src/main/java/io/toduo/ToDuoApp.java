package io.toduo;

import android.app.Application;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;

public final class ToDuoApp extends Application {
    public Repository repository;
    public DisplaySession session;
    public OrientationController orientation;
    @Override public void onCreate() { super.onCreate();repository=new Repository(this);orientation=new OrientationController(this);session=new DisplaySession(this); }
    public static final class Repository {
        public final ToDuoApp app;
        public final ExecutorService io=Executors.newSingleThreadExecutor();
        public final Handler main=new Handler(Looper.getMainLooper());
        public PageDocument.History history=new PageDocument.History(new PageDocument());
        public EditorSettings settings=new EditorSettings();
        public final PageRenderer renderer=new PageRenderer();
        public boolean ready=false;
        public String error;
        public PageDocument.Item draft;
        public PageDocument.Mask erasing;
        public Set<Long> removing=Collections.emptySet();
        public final Viewport viewport=new Viewport();
        private final List<Runnable> listeners=new ArrayList<>();
        private final List<Runnable> inkListeners=new ArrayList<>();
        private final PageStore store;
        private long nextId=1;
        private PageDocument lastWidgetDocument;
        public Repository(ToDuoApp app) {
            this.app=app;store=new PageStore(app.getFilesDir());
            io.execute(()->{try {PageStore.Snapshot s=store.read();if(s.migrated)store.write(s);PageWidget.updateAll(app,s.document);lastWidgetDocument=s.document;main.post(()->{history=new PageDocument.History(s.document);settings=s.settings;for(PageDocument.Item i:s.document.items)nextId=Math.max(nextId,i.id+1);ready=true;notifyChanged();});}
                catch(Exception e){main.post(()->{error=e.getMessage();notifyChanged();});}});
        }
        public void observe(Runnable r) { listeners.add(r); }
        public void unobserve(Runnable r) { listeners.remove(r); }
        public void observeInk(Runnable r) { inkListeners.add(r); }
        public void unobserveInk(Runnable r) { inkListeners.remove(r); }
        public void notifyInkChanged() { for(Runnable r:new ArrayList<>(inkListeners))r.run(); }
        public void notifyChanged() { for(Runnable r:new ArrayList<>(listeners))r.run();notifyInkChanged(); }
        public long newId() { return nextId++; }
        public void commit(PageDocument doc) { clearDraft();if(history.commit(doc)){save();notifyChanged();}else notifyChanged(); }
        public void undo() { clearDraft();if(history.undo()){save();notifyChanged();} }
        public void redo() { clearDraft();if(history.redo()){save();notifyChanged();} }
        public void clearDraft() { draft=null;erasing=null;removing=Collections.emptySet(); }
        public void save() {
            if(!ready)return;
            final PageStore.Snapshot snapshot=new PageStore.Snapshot(history.current,settings);
            io.execute(()->{try {store.write(snapshot);if(lastWidgetDocument!=snapshot.document){PageWidget.updateAll(app,snapshot.document);lastWidgetDocument=snapshot.document;}}
                catch(Exception e){main.post(()->{error=e.getMessage();notifyChanged();});}});
        }
        public void settingsChanged() { save();notifyChanged(); }
        public void refreshWidgets(){
            if(!ready)return;io.execute(()->{try{PageWidget.updateAll(app,store.read().document);}catch(Exception ignored){}});
        }
    }
}
