#ifdef _FLW_VULKAN
#define FLW_LOCATION(index) layout(location = index)
#define FLW_TEXTURE(index) layout(binding = index)
#else
#define FLW_LOCATION(index)
#define FLW_TEXTURE(index)
#endif
