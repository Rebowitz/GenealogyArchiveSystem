// D4-43 CP-01 (CI control only): sets the DEFAULT OWNER (TokenOwner) of this process's own token, so that objects it
// creates without an explicit owner are owned by the given SID. Setting one's own token owner to one's own user SID, or
// to a group the token holds with SE_GROUP_OWNER, needs TOKEN_ADJUST_DEFAULT on one's own token only: no privilege is
// enabled. The service test uses it to reproduce an individual elevated administrator whose objects are owned by the
// individual account (the GAS-P4-026 installer defect), whatever the runner image's default.
using System;
using System.ComponentModel;
using System.Runtime.InteropServices;
using System.Security.Principal;

public static class GasTokenOwner
{
    [StructLayout(LayoutKind.Sequential)]
    private struct TOKEN_OWNER { public IntPtr Owner; }

    [DllImport("advapi32.dll", SetLastError = true)]
    private static extern bool OpenProcessToken(IntPtr process, uint access, out IntPtr token);

    [DllImport("kernel32.dll")]
    private static extern IntPtr GetCurrentProcess();

    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool CloseHandle(IntPtr handle);

    [DllImport("advapi32.dll", SetLastError = true)]
    private static extern bool SetTokenInformation(IntPtr token, int infoClass, ref TOKEN_OWNER info, int length);

    private const uint TOKEN_QUERY = 0x0008;
    private const uint TOKEN_ADJUST_DEFAULT = 0x0080;
    private const int TokenOwner = 4;

    public static void Set(string sid)
    {
        var s = new SecurityIdentifier(sid);
        byte[] b = new byte[s.BinaryLength];
        s.GetBinaryForm(b, 0);
        IntPtr p = Marshal.AllocHGlobal(b.Length);
        try
        {
            Marshal.Copy(b, 0, p, b.Length);
            IntPtr h;
            if (!OpenProcessToken(GetCurrentProcess(), TOKEN_QUERY | TOKEN_ADJUST_DEFAULT, out h)) throw new Win32Exception();
            try
            {
                var o = new TOKEN_OWNER { Owner = p };
                if (!SetTokenInformation(h, TokenOwner, ref o, Marshal.SizeOf(typeof(TOKEN_OWNER)))) throw new Win32Exception();
            }
            finally { CloseHandle(h); }
        }
        finally { Marshal.FreeHGlobal(p); }
    }
}
