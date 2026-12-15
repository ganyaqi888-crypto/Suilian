#include <jni.h>
#include <unistd.h>
#include <fcntl.h>
#include <sys/prctl.h>
#include <signal.h>
#include <stdlib.h>
JNIEXPORT jint JNICALL Java_app_suilian_mobile_Tunnel_spawn(JNIEnv* e,jclass cls,jstring path,jstring dir,jint fd,jint logfd){
 const char *p=(*e)->GetStringUTFChars(e,path,0),*d=(*e)->GetStringUTFChars(e,dir,0);
 pid_t parent=getpid(),pid=fork();
 if(!pid){
  prctl(PR_SET_PDEATHSIG,SIGKILL);
  if(getppid()!=parent||chdir(d)||dup2(fd,3)<0||fcntl(3,F_SETFD,0)<0)_exit(120);
  int f=open("/dev/null",O_RDWR);if(f>=0){dup2(f,0);dup2(logfd,1);dup2(logfd,2);}
  char *args[]={(char*)p,"-d",(char*)d,"-f","config.yaml",NULL};execv(p,args);_exit(121);
 }
 (*e)->ReleaseStringUTFChars(e,path,p);(*e)->ReleaseStringUTFChars(e,dir,d);return pid;
}
#include <sys/wait.h>
#include <errno.h>
JNIEXPORT jint JNICALL Java_app_suilian_mobile_Tunnel_reap(JNIEnv* e,jclass c,jint p){int s=-1;while(waitpid(p,&s,0)<0&&errno==EINTR){}return s;}
