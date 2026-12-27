package com.mobilequest.render;

final class Shaders {
    static final String COLOR_V = "uniform mat4 uMvp;attribute vec3 aPos;attribute vec4 aColor;varying vec4 vColor;"
            + "void main(){vColor=aColor;gl_Position=uMvp*vec4(aPos,1.0);gl_PointSize=3.0;}";
    static final String COLOR_F = "precision mediump float;varying vec4 vColor;void main(){gl_FragColor=vColor;}";
    static final String TEX_V = "uniform mat4 uMvp;attribute vec3 aPos;attribute vec2 aUv;varying vec2 vUv;"
            + "void main(){vUv=aUv;gl_Position=uMvp*vec4(aPos,1.0);}";
    static final String TEX_F = "precision mediump float;uniform sampler2D uTex;uniform float uGlow;varying vec2 vUv;"
            + "void main(){vec4 c=texture2D(uTex,vUv);gl_FragColor=c+vec4(vec3(uGlow)*c.a,0.0);}";
    static final String EXT_V = "uniform mat4 uMvp;uniform mat4 uTex;attribute vec3 aPos;attribute vec2 aUv;varying vec2 vUv;"
            + "void main(){vUv=(uTex*vec4(aUv.x,1.0-aUv.y,0.0,1.0)).xy;gl_Position=uMvp*vec4(aPos,1.0);}";
    static final String EXT_F = "#extension GL_OES_EGL_image_external : require\nprecision mediump float;"
            + "uniform samplerExternalOES uS;varying vec2 vUv;void main(){gl_FragColor=texture2D(uS,vUv);}";
    // Pre-distorsion de barril: compensa el cojin de las lentes. uLens en uv del ojo.
    static final String LENS_V = "attribute vec2 aPos;varying vec2 vP;void main(){vP=aPos;gl_Position=vec4(aPos,0.0,1.0);}";
    static final String LENS_F = "precision mediump float;uniform sampler2D uTex;uniform vec2 uCenter;uniform float uAspect;"
            + "uniform float uScale;uniform float uTan;uniform float uK;varying vec2 vP;"
            + "void main(){vec2 s=vec2((vP.x-uCenter.x)*uAspect,vP.y-uCenter.y)*uScale;float r2=dot(s,s);"
            + "vec2 t=s*(1.0+uK*(0.34*r2+0.55*r2*r2));vec2 uv=t/(2.0*uTan*vec2(uAspect,1.0))+0.5;"
            + "if(uv.x<0.0||uv.x>1.0||uv.y<0.0||uv.y>1.0)gl_FragColor=vec4(0.0,0.0,0.0,1.0);"
            + "else gl_FragColor=texture2D(uTex,uv);}";
}
