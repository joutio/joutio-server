/** Les images envoyées par les joueurs : réduites, stockées, comptées dans leur quota, puis purgées quand plus rien ne les affiche. */
@org.springframework.modulith.ApplicationModule(allowedDependencies = {"shared :: *", "identity :: *"})
package com.joutio.media;
