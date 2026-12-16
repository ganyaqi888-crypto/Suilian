import os,sys,time,threading as th,subprocess as sp,json,re,socket,ipaddress,winreg,ctypes,queue,logging
from pathlib import Path
from logging.handlers import RotatingFileHandler
import tkinter as tk
from tkinter import ttk,messagebox,filedialog
import pystray
from PIL import Image,ImageDraw
from zeroconf import Zeroconf,IPVersion,ServiceBrowser,ServiceStateChange

home=Path(os.environ["LOCALAPPDATA"])/"SuilianDesk"
home.mkdir(exist_ok=True)
logging.basicConfig(handlers=[RotatingFileHandler(home/"events.log",maxBytes=65000,backupCount=1,encoding="utf8")],level=logging.INFO,format="%(asctime)s %(message)s")
logging.getLogger("zeroconf").setLevel(logging.ERROR)
config=home/"settings.json"
def read():
    try: return json.loads(config.read_text("utf-8-sig"))
    except (ValueError,OSError): return {"phones":{}}
def save(c):
    tmp=config.with_suffix(".tmp")
    tmp.write_text(json.dumps(c,ensure_ascii=False),"utf8")
    tmp.replace(config)
def run(adb,*args,code=None):
    try:
        p=sp.run([adb,*args],input=code or "",capture_output=True,encoding="utf8",errors="replace",timeout=12,creationflags=sp.CREATE_NO_WINDOW)
        return p.stdout.strip() if p.returncode==0 else ""
    except (OSError,sp.TimeoutExpired): return ""
def valid(addr):
    try:
        host,port=addr.split(":")
        ip=ipaddress.IPv4Address(host)
        return any(ip in ipaddress.ip_network(n) for n in ("192.168.0.0/16","172.16.0.0/12","10.0.0.0/8")) and port.isdecimal() and 0<int(port)<65536
    except ValueError:return False
def verify(adb,addr):
    lines=run(adb,"-s",addr,"shell","getprop ro.serialno; getprop ro.product.model").splitlines()
    return lines if len(lines)==2 and re.fullmatch(r"[\w.-]{4,80}",lines[0]) and lines[0]!="unknown" else None

wake=th.Event()
events=queue.Queue()
states={}
def update(key,msg):
    if states.get(key)!=msg:
        states[key]=msg
        logging.info("%s %s",key[-4:],msg)
        events.put(("status",None))
kind="_adb-tls-connect._tcp.local."
found={}
def notify(zeroconf,service_type,name,state_change):
    if state_change==ServiceStateChange.Removed: found.pop(name,None)
    else: found[name]=True
    wake.set()
def track():
    # ADB sends a complete list after each transport change. No polling while idle.
    while True:
        try:
            with socket.create_connection(("127.0.0.1",5037),timeout=5) as sock:
                sock.sendall(b"0012host:track-devices")
                def exact(n):
                    data=b""
                    while len(data)<n:
                        block=sock.recv(n-len(data))
                        if not block:raise EOFError
                        data+=block
                    return data
                if exact(4)!=b"OKAY":raise EOFError
                sock.settimeout(None)
                while True:
                    exact(int(exact(4),16))
                    wake.set()
        except (OSError,EOFError,ValueError):
            time.sleep(8)


def monitor():
    z=None
    last={}
    retry={}
    next_refresh=0
    while True:
        try:
            cfg=read()
            adb=cfg.get("adb","")
            phones=cfg["phones"]
            if not phones or not Path(adb).is_file():
                wake.wait(60);wake.clear();continue
            now=time.monotonic()
            for gone in set(retry)-set(phones):retry.pop(gone,None)
            if now>=next_refresh:
                if z:z.close()
                found.clear()
                z=Zeroconf(ip_version=IPVersion.V4Only)
                browser=ServiceBrowser(z,kind,handlers=[notify])
                next_refresh=now+600
            online={line.split()[0] for line in run(adb,"devices").splitlines() if line.endswith("\tdevice")}
            for serial,item in phones.items():
                addr=item["addr"]
                for name in list(found):
                    if not name.startswith("adb-"+serial+"-"):continue
                    info=z.get_service_info(kind,name,timeout=1000)
                    if not info:continue
                    choices=[ip+":"+str(info.port) for ip in info.parsed_addresses(IPVersion.V4Only) if valid(ip+":"+str(info.port))]
                    if choices:
                        addr=choices[0]
                        if name.split("._adb")[0] in online: addr=name.split("._adb")[0]
                        if name.removesuffix(".local.") in online: addr=name.removesuffix(".local.")
                        break
                if addr not in online:
                    last.pop(serial,None)
                    update(serial,"等待设备")
                    if not valid(addr):continue
                    old,until,delay=retry.get(serial,("",0,2))
                    if old==addr and now<until:continue
                    if old!=addr:delay=2
                    run(adb,"connect",addr)
                    retry[serial]=(addr,now+delay,min(120,delay*2))
                elif serial in last and last[serial][0]==addr and now-last[serial][1]<120:continue
                ident=verify(adb,addr)
                if not ident or ident[0]!=serial or ident[1]!=item["model"]:
                    update(serial,"等待设备" if not ident else "设备不匹配，已跳过")
                    last.pop(serial,None)
                    continue
                retry.pop(serial,None)
                if valid(addr) and addr!=item["addr"]:events.put(("addr",(serial,addr)))
                result=run(adb,"-s",addr,"shell","am broadcast --receiver-foreground -a app.suilian.mobile.CHECK -n app.suilian.mobile/.DesktopCheck")
                logging.info("%s verified %s",serial[-4:],addr)
                last[serial]=(addr,now)
                update(serial,"在线  "+addr+("   ·   随连已确认" if "result=130" in result else "   ·   ADB 已确认"))
            wake.wait(5 if retry else 120);wake.clear()
        except Exception:
            logging.exception("monitor")
            time.sleep(10)
def auto(enable=None):
    with winreg.OpenKey(winreg.HKEY_CURRENT_USER,r"Software\Microsoft\Windows\CurrentVersion\Run",0,winreg.KEY_READ|winreg.KEY_SET_VALUE) as k:
        if enable:winreg.SetValueEx(k,"SuilianDesk",0,winreg.REG_SZ,'"'+sys.executable+'" --quiet')
        if enable is False:
            try:winreg.DeleteValue(k,"SuilianDesk")
            except FileNotFoundError:pass
        try:return bool(winreg.QueryValueEx(k,"SuilianDesk")[0])
        except FileNotFoundError:return False
def image():
    im=Image.new("RGBA",(64,64))
    d=ImageDraw.Draw(im)
    d.rounded_rectangle((0,0,63,63),15,fill="#08796d")
    for x,y in [(12,27),(26,13)]:d.ellipse((x,y,x+25,y+25),outline="white",width=5)
    return im

def ui():
    root=tk.Tk()
    root.title("随连助手  1.3.0")
    root.geometry("680x510")
    root.minsize(640,490)
    root.configure(bg="#f4f8f7")
    root.protocol("WM_DELETE_WINDOW",root.withdraw)
    from PIL import ImageTk
    icon=ImageTk.PhotoImage(image())
    root.iconphoto(True,icon)
    style=ttk.Style()
    style.theme_use("clam")
    style.configure("TButton",font=("Microsoft YaHei UI",10),padding=7)
    style.configure("Treeview",rowheight=42,font=("Microsoft YaHei UI",10))
    def label(s,size=10,color="#426268"):
        tk.Label(root,text=s,bg="#f4f8f7",fg=color,font=("Microsoft YaHei UI",size),anchor="w").pack(fill="x",padx=24,pady=4)
    label("随连助手   /   我的设备",17,"#00776b")
    label("只自动重连已添加的手机。关闭窗口后继续在托盘运行。")
    table=ttk.Treeview(root,columns=("device","state"),show="headings",height=3)
    for key,title,width in [("device","设备",170),("state","连接状态",430)]:
        table.heading(key,text=title);table.column(key,width=width)
    table.pack(fill="both",expand=True,padx=24,pady=6)
    def refresh():
        table.delete(*table.get_children())
        for s,p in read()["phones"].items():
            table.insert("","end",iid=s,values=(p.get("label",p["model"]),states.get(s,"正在检查…")))
    def remove():
        if table.selection():
            cfg=read();cfg["phones"].pop(table.selection()[0],None);save(cfg);refresh();wake.set()
    def choose():
        path=filedialog.askopenfilename(title="选择 Android 平台工具中的 adb.exe",filetypes=[("ADB","adb.exe")])
        if path:
            cfg=read();cfg["adb"]=path;save(cfg);wake.set()
    row=ttk.Frame(root);row.pack(fill="x",padx=24)
    start=tk.BooleanVar(value=auto())
    ttk.Checkbutton(row,text="登录自启",variable=start,command=lambda:auto(start.get())).pack(side="left")
    for title,fn in [("移除选中",remove),("选择 ADB",choose),("刷新",wake.set)]:
        ttk.Button(row,text=title,command=fn).pack(side="right")
    label("首次添加   ·   电脑和手机连同一家庭 WiFi",12,"#08796d")
    label("① 手机打开无线调试 → 使用配对码配对。填写弹窗地址和配对码，已配对可跳过。")
    def line(fields,title,fn):
        r=ttk.Frame(root);r.pack(fill="x",padx=24,pady=5)
        entries=[]
        for desc in fields:
            ttk.Label(r,text=desc).pack(side="left")
            e=ttk.Entry(r,width=11 if desc=="配对码" else 22,show="*" if desc=="配对码" else "")
            e.pack(side="left",padx=6);entries.append(e)
        ttk.Button(r,text=title,command=fn).pack(side="right")
        return entries
    def act(pair):
        adb=read().get("adb","")
        if not Path(adb).is_file():return messagebox.showinfo("缺少工具","请先选择 Android SDK 的 adb.exe。")
        addr=(pa if pair else ip).get().strip()
        pin=pc.get().strip();pc.delete(0,"end")
        if not valid(addr) or (pair and not re.fullmatch("[0-9]{6}",pin)):return messagebox.showinfo("检查输入","请填写局域网 IP:端口，配对时需要六位配对码。")
        def work():
            if pair:
                ok="Successfully paired" in run(adb,"pair",addr,code=pin+"\n")
                events.put(("info","配对成功，请继续第二步。" if ok else "配对失败，请核对弹窗地址和配对码。"))
            else:
                run(adb,"connect",addr)
                idn=verify(adb,addr)
                events.put(("add",(idn,addr)) if idn else ("info","连接失败，请确认配对成功，并填写主页面的连接端口。"))
        th.Thread(target=work,daemon=True).start()
    pa,pc=line(["配对地址","配对码"],"配对",lambda:act(True))
    label("② 返回无线调试主页面，填写「IP 地址和端口」。这个端口通常与上一步不同。")
    ip,=line(["连接地址"],"添加手机",lambda:act(False))
    label("地址格式如 192.168.1.5:37001    ·    仅在可信网络使用无线调试")
    def show():
        root.deiconify();root.lift()
    def pump():
        while not events.empty():
            action,data=events.get()
            if action=="show":show()
            elif action=="exit":tray.stop();root.destroy();return
            elif action=="info":messagebox.showinfo("随连助手",data)
            elif action=="add":
                (s,model),addr=data
                cfg=read();cfg["phones"][s]={"model":model,"addr":addr};save(cfg);wake.set()
            elif action=="addr":
                s,addr=data;cfg=read()
                if s in cfg["phones"]:cfg["phones"][s]["addr"]=addr;save(cfg)
            refresh()
        root.after(1000,pump)
    tray=pystray.Icon("SuilianDesk",image(),"随连助手",pystray.Menu(
        pystray.MenuItem("我的设备",lambda:events.put(("show",None)),default=True),
        pystray.MenuItem("退出助手",lambda:events.put(("exit",None)))))
    tray.run_detached()
    refresh();pump()
    if "--quiet" in sys.argv and read()["phones"]:root.withdraw()
    th.Thread(target=track,daemon=True).start()
    th.Thread(target=monitor,daemon=True).start()
    root.mainloop()
if __name__=="__main__":
    api=ctypes.windll.kernel32
    mutex=api.CreateMutexW(None,False,"Local\\SuilianDesk130")
    if api.GetLastError()==183:
        ctypes.windll.user32.MessageBoxW(0,"随连助手已运行，请双击右下角托盘图标。","随连助手",64)
    else:
        import shutil
        cfg=read()
        if not cfg.get("adb"):
            cfg["adb"]=shutil.which("adb") or str(Path(sys.executable).parent/"platform-tools"/"adb.exe")
            save(cfg)
        ui()
