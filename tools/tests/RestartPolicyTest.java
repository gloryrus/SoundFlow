package com.farika.soundflow;
public class RestartPolicyTest {
 public static void main(String[] args){long t=200000;check(RestartPolicy.resume(true,false,true,t,t+1000));check(!RestartPolicy.resume(false,false,true,t,t+1000));check(!RestartPolicy.resume(true,true,true,t,t+1000));check(!RestartPolicy.resume(true,false,false,t,t+1000));check(!RestartPolicy.resume(true,false,true,t,t+120001));check(!RestartPolicy.resume(true,false,true,t,t-1));check(!RestartPolicy.resume(true,false,true,0,t));check(RestartPolicy.resume(true,false,true,t,t+120000));System.out.println("RestartPolicy: 8 checks passed");}
 static void check(boolean b){if(!b)throw new AssertionError();}
}
