package org.lwjgl.glfw;

import java.util.*;

public class GLFWWindowProperties {
    public int width = GLFW.mGLFWWindowWidth;
    public int height = GLFW.mGLFWWindowHeight;
    final WindowState state = new WindowState();
    boolean notifiedFocused, notifiedIconified;
    public int x, y;
    public CharSequence title;
    public boolean shouldClose, isInitialSizeCalled, isCursorEntered;
    public Map<Integer, Integer> inputModes = new HashMap<>();
    public Map<Integer, Integer> windowAttribs = new HashMap<>();
    /** glfwSetWindowUserPointer/GetWindowUserPointer storage (GLFW 3.4). */
    public long userPointer;
    /** glfwSetWindowOpacity/GetWindowOpacity storage (GLFW 3.4). */
    public float opacity = 1f;
}
